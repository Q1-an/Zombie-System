package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import java.util.EnumSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class BileEffects {
    private static final double ATTRACTION_RANGE = 24;
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, ModStarter.MOD_ID);
    private static final DeferredHolder<MobEffect, MobEffect> COATED =
            EFFECTS.register("bile_coated", BileCoatedEffect::new);

    private BileEffects() {}

    static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    static boolean canCoat(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    static void coat(Player player, int ticks) {
        player.addEffect(new MobEffectInstance(COATED, ticks, 0));
    }

    private static final class BileCoatedEffect extends MobEffect {
        BileCoatedEffect() {
            super(MobEffectCategory.HARMFUL, 0x799432);
        }
    }

    static final class HuntGoal extends Goal {
        private final Zombie zombie;
        private final ServerLevel level;
        private ServerPlayer marked;

        HuntGoal(Zombie zombie, ServerLevel level) {
            this.zombie = zombie;
            this.level = level;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        boolean isInLevel(ServerLevel level) {
            return this.level == level;
        }

        @Override
        public boolean canUse() {
            if (Math.floorMod(level.getGameTime() + zombie.getId(), 5) != 0) {
                return false;
            }
            marked = null;
            double nearest = ATTRACTION_RANGE * ATTRACTION_RANGE;
            for (ServerPlayer player : level.players()) {
                double distance = zombie.distanceToSqr(player);
                if (distance <= nearest && isMarked(player)) {
                    marked = player;
                    nearest = distance;
                }
            }
            return marked != null;
        }

        @Override
        public void start() {
            zombie.setTarget(marked);
        }

        @Override
        public boolean canContinueToUse() {
            return marked != null && zombie.getTarget() == marked && marked.level() == level
                    && zombie.distanceToSqr(marked) <= ATTRACTION_RANGE * ATTRACTION_RANGE && isMarked(marked);
        }

        @Override
        public void stop() {
            if (zombie.getTarget() == marked) {
                zombie.setTarget(null);
            }
            marked = null;
        }

        private boolean isMarked(ServerPlayer player) {
            return player.hasEffect(COATED) && canCoat(player) && zombie.canAttack(player);
        }
    }
}
