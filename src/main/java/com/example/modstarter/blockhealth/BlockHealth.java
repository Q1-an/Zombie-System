package com.example.modstarter.blockhealth;

import com.example.modstarter.ModStarter;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class BlockHealth {
    private static final double ROUNDING_MARGIN = 0.00001;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ModStarter.MOD_ID);
    private static final Supplier<AttachmentType<DamageData>> DAMAGE = ATTACHMENTS.register("block_damage",
            () -> AttachmentType.builder(() -> new DamageData())
                    .serialize(DamageData.CODEC, data -> !data.entries.isEmpty()).build());

    private BlockHealth() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        BlockHealthSync.register(modBus);
    }

    public static int maxHp(Level level, BlockPos pos, BlockState state) {
        int ticks = bareHandTicks(level, pos, state);
        return ticks > 1 ? ticks : 0;
    }

    private static int bareHandTicks(Level level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(Blocks.MOVING_PISTON) || state.liquid()) {
            return 0;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || !Float.isFinite(hardness)) {
            return 0;
        }
        float progress = 1.0F / hardness / (state.requiresCorrectToolForDrops() ? 100 : 30);
        if (progress >= 1.0F) {
            return 1;
        }
        if (progress <= 0 || (double) progress * Integer.MAX_VALUE < 1) {
            return 0;
        }
        int ticks = Mth.ceil(1.0 / progress);
        return ticks > 1 && (ticks - 1) * progress >= 1.0F ? ticks - 1 : ticks;
    }

    public static int remainingHp(Level level, BlockPos pos, BlockState state) {
        int max = maxHp(level, pos, state);
        if (max == 0) {
            return 0;
        }
        return Math.max(1, Mth.ceil(remaining(level, pos, state, max) - ROUNDING_MARGIN));
    }

    public static int remainingBareHandTicks(Level level, BlockPos pos, BlockState state) {
        int ticks = bareHandTicks(level, pos, state);
        return ticks <= 1 ? ticks : Math.max(1, Mth.ceil(remaining(level, pos, state, ticks) - ROUNDING_MARGIN));
    }

    private static double remaining(Level level, BlockPos pos, BlockState state, int max) {
        LevelChunk chunk = loadedChunk(level, pos);
        Damage damage = chunk == null ? null : getDamage(chunk, pos.asLong());
        return damage != null && state.is(damage.block()) ? Math.min(damage.hp(), max) : max;
    }

    public static HitResult hit(ServerLevel level, BlockPos pos, BlockState state, double amount,
            BooleanSupplier breakBlock) {
        LevelChunk chunk = loadedChunk(level, pos);
        if (chunk == null || chunk.getBlockState(pos) != state || !(amount > 0) || !Double.isFinite(amount)) {
            return HitResult.REJECTED;
        }
        int max = maxHp(level, pos, state);
        if (max == 0) {
            return HitResult.REJECTED;
        }
        Damage previous = getDamage(chunk, pos.asLong());
        double health = previous != null && state.is(previous.block()) ? Math.min(previous.hp(), max) : max;
        double after = health - amount;
        if (after <= ROUNDING_MARGIN) {
            boolean broke = breakBlock.getAsBoolean();
            return broke && chunk.getBlockState(pos) != state ? HitResult.BROKEN : HitResult.REJECTED;
        }
        store(level, chunk, pos.asLong(), new Damage(state.getBlock(), after));
        return HitResult.DAMAGED;
    }

    public static void onBlockChanged(LevelChunk chunk, BlockPos pos) {
        if (!(chunk.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long packed = pos.asLong();
        Damage damage = getDamage(chunk, packed);
        if (damage != null && !chunk.getBlockState(pos).is(damage.block())) {
            store(level, chunk, packed, null);
        }
    }

    public static List<PistonDamage> capturePistonDamage(ServerLevel level, List<BlockPos> pushed, Direction movement) {
        return pushed.stream().map(pos -> {
            LevelChunk chunk = loadedChunk(level, pos);
            Damage damage = chunk == null ? null : getDamage(chunk, pos.asLong());
            return damage != null && chunk.getBlockState(pos).is(damage.block())
                    ? new PistonDamage(pos.relative(movement), damage) : null;
        }).filter(Objects::nonNull).toList();
    }

    public static void restorePistonDamage(ServerLevel level, List<PistonDamage> moved) {
        for (PistonDamage entry : moved) {
            LevelChunk chunk = loadedChunk(level, entry.pos());
            if (chunk != null && chunk.getBlockState(entry.pos()).is(Blocks.MOVING_PISTON)) {
                BlockEntity blockEntity = chunk.getBlockEntity(entry.pos());
                if (blockEntity instanceof PistonMovingBlockEntity moving && moving.getMovedState().is(entry.damage().block())) {
                    store(level, chunk, entry.pos().asLong(), entry.damage());
                }
            }
        }
    }

    private static void store(ServerLevel level, LevelChunk chunk, long pos, Damage damage) {
        applyUpdate(chunk, pos, damage);
        chunk.setUnsaved(true);
        BlockHealthSync.markChanged(level, chunk.getPos(), pos);
    }

    static void applyUpdate(LevelChunk chunk, long pos, Damage damage) {
        if (damage == null) {
            if (chunk.hasData(DAMAGE)) {
                DamageData data = chunk.getData(DAMAGE);
                data.entries.remove(pos);
                if (data.entries.isEmpty()) {
                    chunk.removeData(DAMAGE);
                }
            }
        } else {
            chunk.getData(DAMAGE).entries.put(pos, damage);
        }
    }

    static Damage getDamage(LevelChunk chunk, long pos) {
        return chunk.hasData(DAMAGE) ? chunk.getData(DAMAGE).entries.get(pos) : null;
    }

    static LevelChunk loadedChunk(Level level, BlockPos pos) {
        return loadedChunk(level, new ChunkPos(pos));
    }

    static LevelChunk loadedChunk(Level level, ChunkPos pos) {
        return level.getChunkSource().getChunkNow(pos.x, pos.z);
    }

    static void forEachDamage(LevelChunk chunk, BiConsumer<Long, Damage> consumer) {
        if (chunk.hasData(DAMAGE)) {
            chunk.getData(DAMAGE).entries.forEach(consumer);
        }
    }

    public enum HitResult {
        DAMAGED, BROKEN, REJECTED
    }

    public record PistonDamage(BlockPos pos, Damage damage) {}

    public record Damage(Block block, double hp) {
        private static final Codec<Damage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Damage::block),
                Codec.DOUBLE.fieldOf("hp").forGetter(Damage::hp)
        ).apply(instance, Damage::new));
    }

    private record StoredDamage(long pos, Damage damage) {
        private static final Codec<StoredDamage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("pos").forGetter(StoredDamage::pos),
                Damage.CODEC.fieldOf("damage").forGetter(StoredDamage::damage)
        ).apply(instance, StoredDamage::new));
    }

    private static final class DamageData {
        private static final Codec<DamageData> CODEC = StoredDamage.CODEC.listOf().xmap(DamageData::new,
                data -> data.entries.entrySet().stream().map(entry -> new StoredDamage(entry.getKey(), entry.getValue())).toList());
        private final Map<Long, Damage> entries = new HashMap<>();

        private DamageData() {}

        private DamageData(List<StoredDamage> stored) {
            for (StoredDamage entry : stored) {
                if (entry.damage().hp() > 0 && Double.isFinite(entry.damage().hp())) {
                    entries.put(entry.pos(), entry.damage());
                }
            }
        }
    }
}
