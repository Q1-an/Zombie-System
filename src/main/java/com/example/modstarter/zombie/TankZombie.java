package com.example.modstarter.zombie;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

final class TankZombie extends ZombiePrototype.SizedZombie implements GeoEntity {
    static final float SCALE = 3.0F;
    private static final int IDLING = 0;
    private static final int ROARING = 1;
    private static final int SWEEPING = 2;
    private static final int ROAR_TICKS = 24;
    private static final int SWEEP_TICKS = 24;
    private static final int SWEEP_WINDUP = 10;
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(TankZombie.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tank.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.tank.walk");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlayAndHold("animation.tank.roar");
    private static final RawAnimation SWEEP = RawAnimation.begin().thenPlayAndHold("animation.tank.sweep");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private long nextRoar;

    TankZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        updateSavedDefaultScale(SCALE, 5.75F, 3.75F);
    }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof ZombieAttackGoal);
        goalSelector.addGoal(2, new StrikeGoal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, IDLING);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 0, state -> state.setAndContinue(
                switch (entityData.get(ACTION)) {
                    case ROARING -> ROAR;
                    case SWEEPING -> SWEEP;
                    default -> state.isMoving() ? WALK : IDLE;
                })));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public float getVoicePitch() {
        return 0.58F;
    }

    private final class StrikeGoal extends ZombieAttackGoal {
        private int actionTicks;

        StrikeGoal() {
            // Pausing navigation for an action must not end the melee goal.
            super(TankZombie.this, 1, true);
        }

        @Override
        public void start() {
            super.start();
            long now = level().getGameTime();
            if (now >= nextRoar) {
                nextRoar = now + 160;
                actionTicks = ROAR_TICKS;
                entityData.set(ACTION, ROARING);
                stopInPlace();
                playSound(SoundEvents.RAVAGER_ROAR, 1.35F, 0.62F);
            }
        }

        @Override
        public void tick() {
            if (actionTicks == 0) {
                super.tick();
                return;
            }
            stopInPlace();
            if (onGround()) {
                setDeltaMovement(0, getDeltaMovement().y, 0);
            }
            LivingEntity target = getTarget();
            boolean sweeping = entityData.get(ACTION) == SWEEPING;
            if (target != null && (!sweeping || actionTicks > SWEEP_TICKS - SWEEP_WINDUP)) {
                double dx = target.getX() - getX();
                double dz = target.getZ() - getZ();
                if (dx * dx + dz * dz > 0.001) {
                    float yaw = (float) (Math.toDegrees(Mth.atan2(dz, dx)) - 90);
                    setYRot(Mth.approachDegrees(getYRot(), yaw, 16));
                }
                getLookControl().setLookAt(target, 30, 30);
            }
            if (--actionTicks == SWEEP_TICKS - SWEEP_WINDUP && sweeping
                    && target != null && target.isAlive() && isWithinMeleeAttackRange(target)
                    && getSensing().hasLineOfSight(target)) {
                swing(InteractionHand.MAIN_HAND);
                doHurtTarget(target);
            }
            if (actionTicks == 0) {
                entityData.set(ACTION, IDLING);
            }
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (canPerformAttack(target)) {
                resetAttackCooldown();
                actionTicks = SWEEP_TICKS;
                entityData.set(ACTION, SWEEPING);
            }
        }

        @Override
        public void stop() {
            super.stop();
            actionTicks = 0;
            entityData.set(ACTION, IDLING);
        }
    }
}
