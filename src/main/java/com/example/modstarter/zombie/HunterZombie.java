package com.example.modstarter.zombie;

import java.util.EnumSet;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

final class HunterZombie extends ZombiePrototype.SizedZombie implements GeoEntity {
    private static final int NORMAL = 0;
    private static final int WINDING_UP = 1;
    private static final int FLYING = 2;
    private static final int LANDING = 3;
    private static final int MAX_FLIGHT_TICKS = 60;
    private static final double POUNCE_RANGE = 8;
    private static final double GROUND_LAUNCH_SPEED = 1.65;
    private static final double WALL_LAUNCH_SPEED = 1.35;
    private static final Direction NO_WALL = Direction.DOWN;
    private static final EntityDataAccessor<Integer> POUNCE_PHASE =
            SynchedEntityData.defineId(HunterZombie.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Direction> CLIMB_WALL =
            SynchedEntityData.defineId(HunterZombie.class, EntityDataSerializers.DIRECTION);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.hunter.idle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.hunter.run");
    private static final RawAnimation CLIMB = RawAnimation.begin().thenLoop("animation.hunter.climb");
    private static final RawAnimation WINDUP = RawAnimation.begin().thenPlayAndHold("animation.hunter.windup");
    private static final RawAnimation WALL_WINDUP = RawAnimation.begin().thenPlayAndHold("animation.hunter.wall_windup");
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenPlayAndHold("animation.hunter.flight");
    private static final RawAnimation LAND = RawAnimation.begin().thenPlayAndHold("animation.hunter.land");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private long nextPounce;

    HunterZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(0, new PounceGoal());
    }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof ZombieAttackGoal);
        goalSelector.addGoal(2, new ZombieAttackGoal(this, 1, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level) {
            @Override
            public void tick() {
                // The spider fallback can issue move commands even after navigation.stop().
                if (entityData.get(POUNCE_PHASE) == NORMAL) {
                    super.tick();
                }
            }
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POUNCE_PHASE, NORMAL);
        builder.define(CLIMB_WALL, NO_WALL);
    }

    Direction climbWall() {
        return entityData.get(CLIMB_WALL);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || entityData.get(POUNCE_PHASE) != NORMAL) return;

        Direction wall = NO_WALL;
        if (isAlive() && getTarget() != null && !isInWater() && !isPassenger()) {
            if (touchesWall(climbWall())) {
                wall = climbWall();
            } else if (horizontalCollision) {
                for (Direction side : Direction.orderedByNearest(this)) {
                    if (touchesWall(side)) {
                        wall = side;
                        break;
                    }
                }
            }
        }
        entityData.set(CLIMB_WALL, wall);
    }

    private boolean touchesWall(Direction side) {
        return side.getAxis().isHorizontal() && level().getBlockCollisions(this, getBoundingBox().deflate(0.001)
                .move(Vec3.atLowerCornerOf(side.getNormal()).scale(0.075))).iterator().hasNext();
    }

    @Override
    public boolean onClimbable() {
        return entityData.get(POUNCE_PHASE) == NORMAL && (climbWall() != NO_WALL || super.onClimbable());
    }

    @Override
    public void travel(Vec3 input) {
        int phase = entityData.get(POUNCE_PHASE);
        if (!level().isClientSide() && phase == WINDING_UP && climbWall() != NO_WALL) {
            setDeltaMovement(Vec3.ZERO);
            resetFallDistance();
            return;
        }
        super.travel(phase == NORMAL ? input : Vec3.ZERO);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 0, state -> {
            int phase = entityData.get(POUNCE_PHASE);
            boolean onWall = climbWall() != NO_WALL;
            boolean running = phase == NORMAL && !onWall && state.isMoving();
            state.getController().setAnimationSpeed(running ? Mth.clamp(state.getLimbSwingAmount() * 1.6F, 0.45F, 1.6F) : 1);
            return state.setAndContinue(switch (phase) {
                    case WINDING_UP -> onWall ? WALL_WINDUP : WINDUP;
                    case FLYING -> FLIGHT;
                    case LANDING -> LAND;
                    default -> onWall ? CLIMB : running ? RUN : IDLE;
                });
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    private final class PounceGoal extends Goal {
        private Player victim;
        private Direction launchWall = NO_WALL;
        private int windup;
        private int flight;
        private int recovery;
        private boolean struck;

        PounceGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            Direction wall = onGround() ? NO_WALL : climbWall();
            if (level().getGameTime() < nextPounce || (!onGround() && !touchesWall(wall)) || isInWater()
                    || !(getTarget() instanceof Player player) || !BileEffects.canCoat(player)) {
                return false;
            }
            double distance = distanceToSqr(player);
            if (distance < 9 || distance > POUNCE_RANGE * POUNCE_RANGE || !getSensing().hasLineOfSight(player)
                    || !canLaunchToward(player, wall)) {
                return false;
            }
            victim = player;
            launchWall = wall;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return recovery > 0 || flight > 0 || (windup > 0 && victim != null
                    && victim.level() == level() && BileEffects.canCoat(victim));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            windup = 12;
            flight = 0;
            recovery = 0;
            struck = false;
            stopInPlace();
            brakeOnGround();
            hasImpulse = true;
            entityData.set(CLIMB_WALL, launchWall);
            entityData.set(POUNCE_PHASE, WINDING_UP);
        }

        @Override
        public void tick() {
            if (recovery > 0) {
                brakeOnGround();
                recovery--;
                return;
            }
            if (windup > 0) {
                if (isInWater() || (launchWall != NO_WALL && !touchesWall(launchWall))) {
                    windup = 0;
                    entityData.set(CLIMB_WALL, NO_WALL);
                    entityData.set(POUNCE_PHASE, NORMAL);
                    return;
                }
                brakeOnGround();
                if (launchWall == NO_WALL) getLookControl().setLookAt(victim, 45, 45);
                if (--windup == 0) {
                    if (getSensing().hasLineOfSight(victim) && distanceToSqr(victim) <= POUNCE_RANGE * POUNCE_RANGE
                            && canLaunchToward(victim, launchWall)) {
                        launch();
                    } else {
                        entityData.set(CLIMB_WALL, NO_WALL);
                        entityData.set(POUNCE_PHASE, NORMAL);
                    }
                }
                return;
            }
            if (flight <= 0) return;
            if (!struck && victim.level() == level() && BileEffects.canCoat(victim)
                    && getBoundingBox().inflate(0.35).intersects(victim.getBoundingBox())
                    && getSensing().hasLineOfSight(victim)) {
                doHurtTarget(victim);
                struck = true;
            }
            if (flight < MAX_FLIGHT_TICKS - 1 && onGround()) {
                flight = 0;
                recovery = 6;
                stopInPlace();
                brakeOnGround();
                hasImpulse = true;
                entityData.set(POUNCE_PHASE, LANDING);
            } else {
                flight--;
            }
        }

        private boolean canLaunchToward(Player player, Direction wall) {
            if (wall == NO_WALL) return true;
            Vec3 offset = player.position().subtract(position());
            Vec3 horizontal = new Vec3(offset.x, 0, offset.z).normalize();
            return horizontal.dot(Vec3.atLowerCornerOf(wall.getOpposite().getNormal())) >= 0.15;
        }

        private void launch() {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
            Vec3 direction = new Vec3(offset.x, 0, offset.z).normalize();
            double horizontalSpeed = GROUND_LAUNCH_SPEED;
            double verticalSpeed = 0.62;
            if (launchWall != NO_WALL) {
                horizontalSpeed = WALL_LAUNCH_SPEED;
                // Approximate flight time with vanilla's airborne horizontal drag.
                double travelTicks = Math.max(2,
                        Math.log1p(-0.09 * offset.horizontalDistance() / horizontalSpeed) / Math.log(0.91));
                verticalSpeed = Mth.clamp(offset.y / travelTicks + 0.04 * travelTicks, -0.85, 0.85);
            }
            float yaw = (float) Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            entityData.set(CLIMB_WALL, NO_WALL);
            entityData.set(POUNCE_PHASE, FLYING);
            setDeltaMovement(direction.x * horizontalSpeed, verticalSpeed, direction.z * horizontalSpeed);
            hasImpulse = true;
            flight = MAX_FLIGHT_TICKS;
        }

        private void brakeOnGround() {
            if (onGround()) {
                setDeltaMovement(0, getDeltaMovement().y, 0);
            }
        }

        @Override
        public void stop() {
            entityData.set(POUNCE_PHASE, NORMAL);
            Direction wall = !onGround() && !isInWater() && touchesWall(launchWall) ? launchWall : NO_WALL;
            entityData.set(CLIMB_WALL, wall);
            nextPounce = level().getGameTime() + 100;
            victim = null;
        }
    }
}
