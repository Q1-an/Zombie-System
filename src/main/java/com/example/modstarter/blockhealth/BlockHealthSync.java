package com.example.modstarter.blockhealth;

import com.example.modstarter.ModStarter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class BlockHealthSync {
    private static final int MAX_UPDATES_PER_PACKET = 512;
    private static final Map<ServerLevel, Map<ChunkPos, Set<Long>>> DIRTY = new WeakHashMap<>();

    private BlockHealthSync() {}

    static void register(IEventBus modBus) {
        modBus.addListener(BlockHealthSync::registerPayload);
        NeoForge.EVENT_BUS.addListener(BlockHealthSync::sendChunkSnapshot);
        NeoForge.EVENT_BUS.addListener(BlockHealthSync::flushChanges);
    }

    private static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Update.TYPE, Update.CODEC,
                (payload, context) -> apply(context.player().level(), payload));
    }

    private static void apply(Level level, Update payload) {
        if (!level.isClientSide()) {
            return;
        }
        LevelChunk chunk = BlockHealth.loadedChunk(level, payload.chunk());
        if (chunk == null) {
            return;
        }
        for (Change change : payload.changes()) {
            if (new ChunkPos(BlockPos.of(change.pos())).equals(payload.chunk())) {
                BlockHealth.applyUpdate(chunk, change.pos(), change.damage());
            }
        }
    }

    static void markChanged(ServerLevel level, ChunkPos chunk, long pos) {
        DIRTY.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(chunk, ignored -> new HashSet<>()).add(pos);
    }

    private static void sendChunkSnapshot(ChunkWatchEvent.Sent event) {
        List<Change> changes = new ArrayList<>();
        BlockHealth.forEachDamage(event.getChunk(), (pos, damage) -> changes.add(new Change(pos, damage)));
        send(event.getPos(), changes, payload -> PacketDistributor.sendToPlayer(event.getPlayer(), payload));
    }

    private static void flushChanges(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Map<ChunkPos, Set<Long>> pending = DIRTY.remove(level);
        if (pending == null) {
            return;
        }
        pending.forEach((pos, positions) -> {
            LevelChunk chunk = BlockHealth.loadedChunk(level, pos);
            if (chunk != null) {
                List<Change> changes = positions.stream()
                        .map(packed -> new Change(packed, BlockHealth.getDamage(chunk, packed))).toList();
                send(pos, changes, payload -> PacketDistributor.sendToPlayersTrackingChunk(level, pos, payload));
            }
        });
    }

    private static void send(ChunkPos pos, List<Change> changes, Consumer<Update> recipient) {
        for (int start = 0; start < changes.size(); start += MAX_UPDATES_PER_PACKET) {
            int end = Math.min(changes.size(), start + MAX_UPDATES_PER_PACKET);
            recipient.accept(new Update(pos, List.copyOf(changes.subList(start, end))));
        }
    }

    private record Change(long pos, BlockHealth.Damage damage) {}

    private record Update(ChunkPos chunk, List<Change> changes) implements CustomPacketPayload {
        private static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "block_health"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.of(
                (buffer, update) -> update.write(buffer), Update::read);

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeLong(chunk.toLong());
            buffer.writeVarInt(changes.size());
            for (Change change : changes) {
                buffer.writeLong(change.pos());
                BlockHealth.Damage damage = change.damage();
                buffer.writeVarInt(damage == null ? 0 : BuiltInRegistries.BLOCK.getId(damage.block()) + 1);
                if (damage != null) {
                    buffer.writeDouble(damage.hp());
                }
            }
        }

        private static Update read(RegistryFriendlyByteBuf buffer) {
            ChunkPos chunk = new ChunkPos(buffer.readLong());
            int size = buffer.readVarInt();
            if (size < 0 || size > MAX_UPDATES_PER_PACKET) {
                throw new IllegalArgumentException("Invalid block health update count: " + size);
            }
            List<Change> changes = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                long pos = buffer.readLong();
                int blockId = buffer.readVarInt();
                BlockHealth.Damage damage = blockId == 0 ? null
                        : new BlockHealth.Damage(BuiltInRegistries.BLOCK.byId(blockId - 1), buffer.readDouble());
                changes.add(new Change(pos, damage));
            }
            return new Update(chunk, changes);
        }

        @Override
        public Type<Update> type() {
            return TYPE;
        }
    }
}
