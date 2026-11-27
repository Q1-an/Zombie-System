package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class OrdinaryZombieAppearance {
    private static final int ORDINARY_COUNT = 4;
    private static final int AGILE_COUNT = 2;
    static final int COUNT = ORDINARY_COUNT + AGILE_COUNT;
    static final int TRACK_RUNNER = ORDINARY_COUNT;
    static final int BASKETBALL = ORDINARY_COUNT + 1;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ModStarter.MOD_ID);
    private static final Supplier<AttachmentType<Integer>> APPEARANCE = ATTACHMENTS.register("ordinary_zombie_appearance",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.intRange(0, COUNT - 1)).sync(ByteBufCodecs.VAR_INT).build());

    private OrdinaryZombieAppearance() {}

    static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    static void assignOnJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Zombie zombie)) {
            return;
        }
        if (zombie.getType() == ZombiePrototype.AGILE_ZOMBIE.get()) {
            assign(zombie, ORDINARY_COUNT, AGILE_COUNT);
        } else if (zombie.getType() == EntityType.ZOMBIE || zombie.getType() == ZombiePrototype.MEDIUM_ZOMBIE.get()) {
            assign(zombie, 0, ORDINARY_COUNT);
        }
    }

    private static void assign(Zombie zombie, int first, int count) {
        int stored = zombie.getExistingData(APPEARANCE).orElse(-1);
        if (stored < first || stored >= first + count) {
            zombie.setData(APPEARANCE, first + zombie.getRandom().nextInt(count));
        }
    }

    static int get(Zombie zombie) {
        boolean agile = zombie.getType() == ZombiePrototype.AGILE_ZOMBIE.get();
        int first = agile ? ORDINARY_COUNT : 0;
        int stored = zombie.getExistingData(APPEARANCE).orElse(first);
        return stored >= first && stored < first + (agile ? AGILE_COUNT : ORDINARY_COUNT) ? stored : first;
    }
}
