package com.example.modstarter.blockhealth;

import com.example.modstarter.ModStarter;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = ModStarter.MOD_ID, value = Dist.CLIENT)
public final class BlockHealthCracks {
    private static final Map<Long, Crack> VISIBLE = new HashMap<>();
    private static ClientLevel lastLevel;
    private static int nextId = -1;
    private static int ticks;

    private BlockHealthCracks() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (lastLevel != level) {
            VISIBLE.clear();
            nextId = -1;
            lastLevel = level;
        }
        if (level == null || minecraft.getCameraEntity() == null || ++ticks % 4 != 0) {
            return;
        }

        BlockPos camera = minecraft.getCameraEntity().blockPosition();
        ChunkPos center = new ChunkPos(camera);
        for (int x = center.x - 2; x <= center.x + 2; x++) {
            for (int z = center.z - 2; z <= center.z + 2; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    BlockHealth.forEachDamage(chunk, (packed, damage) -> show(level, chunk, camera, packed, damage));
                }
            }
        }
        Iterator<Map.Entry<Long, Crack>> iterator = VISIBLE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, Crack> entry = iterator.next();
            if (entry.getValue().seen() != ticks) {
                level.destroyBlockProgress(entry.getValue().id(), BlockPos.of(entry.getKey()), -1);
                iterator.remove();
            }
        }
    }

    private static void show(ClientLevel level, LevelChunk chunk, BlockPos camera, long packed, BlockHealth.Damage damage) {
        BlockPos pos = BlockPos.of(packed);
        if (pos.distSqr(camera) > 32 * 32) {
            return;
        }
        BlockState state = chunk.getBlockState(pos);
        if (!state.is(damage.block())) {
            return;
        }
        int max = BlockHealth.maxHp(level, pos, state);
        if (max <= 0 || damage.hp() >= max) {
            return;
        }
        int stage = Mth.clamp(Mth.floor(10 * (1 - damage.hp() / max)), 0, 9);
        Crack previous = VISIBLE.get(packed);
        int id = previous == null ? nextId-- : previous.id();
        if (previous == null || stage != previous.stage() || ticks % 160 == 0) {
            level.destroyBlockProgress(id, pos, stage);
        }
        VISIBLE.put(packed, new Crack(id, stage, ticks));
    }

    private record Crack(int id, int stage, int seen) {}
}
