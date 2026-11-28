package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.ticks.ScheduledTick;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ZombiePrototype {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ModStarter.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ModStarter.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends Block>> BLOCK_TYPES =
            DeferredRegister.create(Registries.BLOCK_TYPE, ModStarter.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModStarter.MOD_ID);
    private static final String CORPSE_HANDLED = ModStarter.MOD_ID + ":corpse_handled";

    static final Supplier<CorpseBlock> CORPSE = BLOCKS.registerBlock("zombie_corpse", CorpseBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.8F).sound(SoundType.HONEY_BLOCK)
                    .noOcclusion().isViewBlocking((state, level, pos) -> false));
    private static final DeferredItem<CorpseBlockItem> CORPSE_ITEM =
            ITEMS.registerItem("zombie_corpse", properties -> new CorpseBlockItem(CORPSE.get(), properties));
    private static final double AGILE_MOVEMENT_SPEED = 0.23F * 1.5;
    static final float AGILE_SCALE = 1.07F;
    static final Supplier<EntityType<SizedZombie>> MEDIUM_ZOMBIE = registerZombie("medium_zombie", 1.95F, 1.74F);
    // The dimension values are scaled later. Keep the final height just under a two-block opening.
    static final Supplier<EntityType<SizedZombie>> AGILE_ZOMBIE =
            registerZombie("agile_zombie", 1.99F / AGILE_SCALE, 1.81F / AGILE_SCALE);
    static final Supplier<EntityType<VomiterZombie>> VOMITER = ENTITIES.register("vomiter", () ->
            EntityType.Builder.of(VomiterZombie::new, MobCategory.MONSTER)
                    .sized(1.12F, VomiterZombie.STANDING_HEIGHT).eyeHeight(1.67F).clientTrackingRange(10)
                    .build(ModStarter.MOD_ID + ":vomiter"));
    private static final DeferredItem<DeferredSpawnEggItem> MEDIUM_EGG =
            registerEgg("medium_zombie_spawn_egg", MEDIUM_ZOMBIE, 0x3C7043, 0x478D9B);
    private static final DeferredItem<DeferredSpawnEggItem> AGILE_EGG =
            registerEgg("agile_zombie_spawn_egg", AGILE_ZOMBIE, 0x404E51, 0xBAA188);
    private static final DeferredItem<DeferredSpawnEggItem> VOMITER_EGG =
            registerEgg("vomiter_spawn_egg", VOMITER, 0x485035, 0x9AAB46);
    static final Supplier<EntityType<HunterZombie>> HUNTER = ENTITIES.register("hunter", () ->
            EntityType.Builder.of(HunterZombie::new, MobCategory.MONSTER)
                    .sized(0.49F, 1.95F).eyeHeight(1.72F).clientTrackingRange(10)
                    .build(ModStarter.MOD_ID + ":hunter"));
    private static final DeferredItem<DeferredSpawnEggItem> HUNTER_EGG =
            registerEgg("hunter_spawn_egg", HUNTER, 0x30303D, 0x68505C);
    static final Supplier<EntityType<TankZombie>> TANK = ENTITIES.register("tank", () ->
            EntityType.Builder.of(TankZombie::new, MobCategory.MONSTER)
                    .sized(1.28F, 2.0F).eyeHeight(1.72F).clientTrackingRange(16)
                    .build(ModStarter.MOD_ID + ":tank"));
    private static final DeferredItem<DeferredSpawnEggItem> TANK_EGG =
            registerEgg("tank_spawn_egg", TANK, 0x574740, 0xA89C87);
    static final Supplier<EntityType<ChargerZombie>> CHARGER = ENTITIES.register("charger", () ->
            EntityType.Builder.of(ChargerZombie::new, MobCategory.MONSTER)
                    .sized(1.16F, 2.0F).eyeHeight(1.76F).clientTrackingRange(16)
                    .build(ModStarter.MOD_ID + ":charger"));
    private static final DeferredItem<DeferredSpawnEggItem> CHARGER_EGG =
            registerEgg("charger_spawn_egg", CHARGER, 0x8B6135, 0x683F3A);

    private ZombiePrototype() {}

    public static void register(IEventBus modBus) {
        BLOCK_TYPES.register("zombie_corpse", () -> CorpseBlock.CODEC);
        BLOCK_TYPES.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        OrdinaryZombieAppearance.register(modBus);
        BileEffects.register(modBus);
        modBus.addListener(ZombiePrototype::registerAttributes);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZombiePrototype::onZombieDeath);
        NeoForge.EVENT_BUS.addListener(ZombiePrototype::refreshLoadedCorpses);
        NeoForge.EVENT_BUS.addListener(ZombiePrototype::configureFallingCorpse);
        NeoForge.EVENT_BUS.addListener(ZombiePrototype::attachDigGoal);
        NeoForge.EVENT_BUS.addListener(OrdinaryZombieAppearance::assignOnJoin);
    }

    private static Supplier<EntityType<SizedZombie>> registerZombie(String name, float height, float eyeHeight) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(SizedZombie::new, MobCategory.MONSTER)
                .sized(0.6F, height).eyeHeight(eyeHeight).clientTrackingRange(8)
                .build(ModStarter.MOD_ID + ":" + name));
    }

    private static DeferredItem<DeferredSpawnEggItem> registerEgg(String name,
            Supplier<? extends EntityType<? extends Zombie>> type, int baseColor, int spotColor) {
        return ITEMS.registerItem(name, properties -> new DeferredSpawnEggItem(type, baseColor, spotColor, properties));
    }

    public static ItemStack creativeTabIcon() {
        return new ItemStack(MEDIUM_EGG.get());
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(MEDIUM_EGG.get());
        output.accept(AGILE_EGG.get());
        output.accept(VOMITER_EGG.get());
        output.accept(HUNTER_EGG.get());
        output.accept(TANK_EGG.get());
        output.accept(CHARGER_EGG.get());
        output.accept(createCorpseStack(1));
        output.accept(createCorpseStack(2));
        output.accept(createCorpseStack(3));
    }

    static ItemStack createCorpseStack(int size) {
        ItemStack stack = new ItemStack(CORPSE_ITEM.get());
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(CorpseBlock.SIZE, size));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("block.mod_starter.zombie_corpse.size." + size));
        return stack;
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(MEDIUM_ZOMBIE.get(), Zombie.createAttributes().add(Attributes.SCALE, 1.00).build());
        event.put(AGILE_ZOMBIE.get(), Zombie.createAttributes()
                .add(Attributes.MOVEMENT_SPEED, AGILE_MOVEMENT_SPEED)
                .add(Attributes.SCALE, AGILE_SCALE).build());
        event.put(VOMITER.get(), Zombie.createAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.145)
                .add(Attributes.MAX_HEALTH, 38)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.SCALE, VomiterZombie.SCALE).build());
        event.put(HUNTER.get(), Zombie.createAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.23F * 1.8)
                .add(Attributes.SCALE, 1.5).build());
        event.put(TANK.get(), Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 120)
                .add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.ATTACK_KNOCKBACK, 3.5)
                .add(Attributes.SCALE, TankZombie.SCALE).build());
        event.put(CHARGER.get(), Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 84)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.19)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.SCALE, ChargerZombie.SCALE).build());
    }

    private static void configureFallingCorpse(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof FallingBlockEntity falling
                && falling.getBlockState().getBlock() instanceof CorpseBlock) {
            // Vanilla's cancel-drop path calls the block's impact hook without placing or dropping sand-style items.
            falling.disableDrop();
            falling.dropItem = false;
        }
    }

    private static void attachDigGoal(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Zombie zombie)
                || !isPrototypeZombie(zombie) || zombie instanceof VomiterZombie
                || zombie instanceof HunterZombie || zombie instanceof TankZombie || zombie instanceof ChargerZombie) {
            return;
        }
        if (zombie.getType() == EntityType.ZOMBIE || zombie.getType() == MEDIUM_ZOMBIE.get()) {
            boolean present = false;
            for (var wrapped : List.copyOf(zombie.targetSelector.getAvailableGoals())) {
                if (wrapped.getGoal() instanceof BileEffects.HuntGoal hunt) {
                    if (hunt.isInLevel(level)) {
                        present = true;
                    } else {
                        zombie.targetSelector.removeGoal(hunt);
                    }
                }
            }
            if (!present) {
                zombie.targetSelector.addGoal(0, new BileEffects.HuntGoal(zombie, level));
            }
        }
        if (zombie.targetSelector.getAvailableGoals().stream()
                .noneMatch(wrapped -> wrapped.getGoal() instanceof DigPlayerTargetGoal)) {
            zombie.targetSelector.addGoal(2, new DigPlayerTargetGoal(zombie));
        }
        for (var wrapped : List.copyOf(zombie.goalSelector.getAvailableGoals())) {
            if (wrapped.getGoal() instanceof BreakDoorGoal doorGoal) {
                zombie.goalSelector.removeGoal(doorGoal);
                zombie.goalSelector.addGoal(wrapped.getPriority(), new NonPlayerDoorGoal(zombie, doorGoal));
            }
            if (wrapped.getGoal() instanceof ZombieDigGoal goal) {
                if (goal.isInLevel(level)) {
                    return;
                }
                zombie.goalSelector.removeGoal(goal);
            }
        }
        zombie.goalSelector.addGoal(0, new ZombieDigGoal(zombie, level));
    }

    private static boolean isPrototypeZombie(Zombie zombie) {
        return zombie instanceof SizedZombie || zombie.getType() == EntityType.ZOMBIE;
    }

    private static void refreshLoadedCorpses(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        CorpseBlock corpse = CORPSE.get();
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (!section.maybeHas(state -> state.is(corpse))) {
                continue;
            }
            int baseY = chunk.getSectionYFromSectionIndex(index) * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (section.getBlockState(x, y, z).is(corpse)) {
                            BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y,
                                    chunk.getPos().getMinBlockZ() + z);
                            chunk.getBlockTicks().schedule(
                                    new ScheduledTick<>(corpse, pos, level.getGameTime() + 2, level.nextSubTickCount()));
                        }
                    }
                }
            }
        }
    }

    private static void onZombieDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Zombie zombie) || !(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        if (!isPrototypeZombie(zombie)) {
            return;
        }
        if (zombie.getPersistentData().getBoolean(CORPSE_HANDLED)) {
            return;
        }
        zombie.getPersistentData().putBoolean(CORPSE_HANDLED, true);

        if (zombie instanceof VomiterZombie vomiter) {
            vomiter.burst(level);
        }
        if (zombie instanceof VomiterZombie || zombie instanceof TankZombie || zombie instanceof ChargerZombie) {
            int count = zombie.getRandom().nextIntBetweenInclusive(3, 5);
            CorpsePile.scatterLargeCorpses(level, zombie, CORPSE.get(), count);
            return;
        }
        int count = 1;
        if (!zombie.isBaby()) {
            int roll = zombie.getRandom().nextInt(100);
            count = roll < 60 ? 1 : roll < 68 ? 2 : 0;
        }
        if (count > 0) {
            CorpsePile.addLargeCorpses(level, zombie, CORPSE.get(), count);
        }
    }

    private static final class DigPlayerTargetGoal extends NearestAttackableTargetGoal<Player> {
        DigPlayerTargetGoal(Zombie zombie) {
            super(zombie, Player.class, false);
        }
    }

    private static final class NonPlayerDoorGoal extends Goal {
        private final Zombie zombie;
        private final BreakDoorGoal door;

        NonPlayerDoorGoal(Zombie zombie, BreakDoorGoal door) {
            this.zombie = zombie;
            this.door = door;
            setFlags(door.getFlags());
        }

        private boolean canBreakDoor() {
            return zombie.canBreakDoors() && !(zombie.getTarget() instanceof Player);
        }

        @Override
        public boolean canUse() {
            return canBreakDoor() && door.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return canBreakDoor() && door.canContinueToUse();
        }

        @Override
        public void start() {
            door.start();
        }

        @Override
        public void stop() {
            door.stop();
        }

        @Override
        public void tick() {
            door.tick();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return door.requiresUpdateEveryTick();
        }
    }

    static class SizedZombie extends Zombie {
        SizedZombie(EntityType<? extends Zombie> type, Level level) {
            super(type, level);
        }

        protected final void updateSavedDefaultScale(float currentScale, float... previousScales) {
            var scale = getAttribute(Attributes.SCALE);
            if (scale == null) return;
            for (float previousScale : previousScales) {
                if (scale.getBaseValue() == previousScale) {
                    scale.setBaseValue(currentScale);
                    return;
                }
            }
        }

        @Override
        public void setBaby(boolean baby) {
            super.setBaby(false);
        }

        @Override
        protected boolean convertsInWater() {
            return false;
        }
    }
}
