package com.example.modstarter.zombie;

import com.example.modstarter.blockhealth.BlockHealth;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;

final class ZombieDigGoal extends Goal {
    private static final double DIG_REACH_SQUARED = 4.5 * 4.5;

    private final Zombie zombie;
    private final ServerLevel level;
    private List<ZombieDigRoute.Step> route = List.of();
    private int nextStep;
    private int stepTicks;
    private long nextPlan;
    private long nextAttack;
    private Vec3 plannedTarget;
    private BlockPos blockedPos;
    private long blockedUntil;
    private BlockPos miningPos;
    private BlockState miningState;
    private int miningTicks;
    private NodeEvaluator walkEvaluator;
    private boolean couldOpenDoors;

    ZombieDigGoal(Zombie zombie, ServerLevel level) {
        this.zombie = zombie;
        this.level = level;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    boolean isInLevel(ServerLevel level) {
        return this.level == level;
    }

    @Override
    public boolean canUse() {
        return zombie.getTarget() instanceof Player player && player.isAlive()
                && !player.isCreative() && !player.isSpectator();
    }

    @Override
    public void start() {
        // Closed doors must be scored as a dig, including for zombies that can normally break doors.
        walkEvaluator = zombie.getNavigation().getNodeEvaluator();
        couldOpenDoors = walkEvaluator.canOpenDoors();
        walkEvaluator.setCanOpenDoors(false);
        zombie.stopInPlace();
        zombie.setAggressive(true);
        nextPlan = level.getGameTime() + zombie.getRandom().nextInt(12);
    }

    @Override
    public void stop() {
        resetRoute();
        zombie.stopInPlace();
        walkEvaluator.setCanOpenDoors(couldOpenDoors);
        zombie.setAggressive(false);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!canUse() || !(zombie.getTarget() instanceof Player target)) {
            return;
        }
        long now = level.getGameTime();
        if (zombie.isWithinMeleeAttackRange(target) && zombie.getSensing().hasLineOfSight(target)) {
            resetRoute();
            nextPlan = now;
            zombie.stopInPlace();
            zombie.getLookControl().setLookAt(target, 30, 30);
            if (now >= nextAttack) {
                zombie.swing(InteractionHand.MAIN_HAND);
                zombie.doHurtTarget(target);
                nextAttack = now + 20;
            }
            return;
        }

        if (!route.isEmpty() && (target.position().distanceToSqr(plannedTarget) > 4.0
                || !EventHooks.canEntityGrief(level, zombie))) {
            resetRoute();
            nextPlan = now;
        }
        if (now >= nextPlan && !ZombieDigRoute.tryScheduleWalkPlan(level)) {
            nextPlan = now + 1 + zombie.getRandom().nextInt(4);
        }
        if (now >= nextPlan) {
            nextPlan = now + 26 + zombie.getRandom().nextInt(12);
            Path walking = zombie.getNavigation().createPath(target, 0);
            double walkingTicks = walking != null && walking.canReach()
                    ? ZombieDigRoute.vanillaTicks(zombie, walking) : Double.POSITIVE_INFINITY;
            if (route.isEmpty()) {
                plan(target, walking, walkingTicks);
            } else if (walkingTicks < Double.POSITIVE_INFINITY && walkingTicks <= remainingRouteTicks()) {
                resetRoute();
                zombie.getNavigation().moveTo(walking, 1.0);
            }
        }
        if (route.isEmpty()) {
            zombie.getLookControl().setLookAt(target, 30, 30);
        } else {
            followRoute();
        }
    }

    private void plan(Player target, Path walking, double walkingTicks) {
        BlockPos here = zombie.blockPosition();
        BlockPos there = target.blockPosition();
        double directTicks = (Math.abs(here.getX() - there.getX()) + Math.abs(here.getZ() - there.getZ()))
                / ZombieDigRoute.walkSpeed(zombie);
        if (walkingTicks > directTicks && EventHooks.canEntityGrief(level, zombie) && !zombie.isInWater()) {
            if (ZombieDigRoute.hasSearchBudget(level)) {
                route = ZombieDigRoute.find(level, zombie, target.position(), walkingTicks, this::canDig);
            } else {
                nextPlan = level.getGameTime() + 3 + zombie.getRandom().nextInt(5);
            }
        }
        if (route.isEmpty()) {
            if (walking != null) {
                zombie.getNavigation().moveTo(walking, 1.0);
            }
        } else {
            plannedTarget = target.position();
            nextStep = 0;
            stepTicks = 0;
            zombie.stopInPlace();
        }
    }

    private double remainingRouteTicks() {
        Set<BlockPos> counted = new HashSet<>();
        Vec3 previous = zombie.position();
        double ticks = 0;
        for (int i = nextStep; i < route.size(); i++) {
            ZombieDigRoute.Step step = route.get(i);
            ticks += previous.distanceTo(step.feet()) / ZombieDigRoute.walkSpeed(zombie);
            previous = step.feet();
            for (BlockPos pos : step.blockers()) {
                if (!level.isLoaded(pos)) {
                    return Double.POSITIVE_INFINITY;
                }
                BlockState state = level.getBlockState(pos);
                if (state.getCollisionShape(level, pos).isEmpty() || !counted.add(pos)) {
                    continue;
                }
                int duration = BlockHealth.remainingBareHandTicks(level, pos, state);
                if (duration == 0) {
                    return Double.POSITIVE_INFINITY;
                }
                ticks += duration;
            }
        }
        return ticks;
    }

    private void followRoute() {
        ZombieDigRoute.Step step = route.get(nextStep);
        BlockPos blocker = null;
        double nearest = Double.POSITIVE_INFINITY;
        BlockPos firstBlocked = null;
        for (BlockPos pos : step.blockers()) {
            if (!level.isLoaded(pos)) {
                retryRoute();
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            if (firstBlocked == null) {
                firstBlocked = pos;
            }
            double distance = zombie.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos));
            if ((pos.equals(miningPos) || distance < nearest) && canDig(pos) && canReachBlock(pos, state)) {
                blocker = pos;
                nearest = pos.equals(miningPos) ? 0 : distance;
            }
        }
        if (blocker != null) {
            stepTicks = 0;
            dig(blocker);
            return;
        }
        stopDigging();
        if (firstBlocked != null) {
            // The last waypoint may have been reached off-center, with the next block around the corner.
            Vec3 approach = nextStep == 0 ? Vec3.atBottomCenterOf(zombie.blockPosition()) : route.get(nextStep - 1).feet();
            zombie.getMoveControl().setWantedPosition(approach.x, approach.y, approach.z, 1.0);
            if (++stepTicks > 16) {
                skipBlock(firstBlocked);
            }
            return;
        }

        Vec3 feet = step.feet();
        double dx = zombie.getX() - feet.x;
        double dz = zombie.getZ() - feet.z;
        if (dx * dx + dz * dz <= 0.25 * 0.25 && Math.abs(zombie.getY() - feet.y) <= 0.4) {
            stepTicks = 0;
            if (++nextStep == route.size()) {
                retryRoute();
            }
        } else if (++stepTicks > Math.max(35, 3 / ZombieDigRoute.walkSpeed(zombie))) {
            retryRoute();
        } else {
            zombie.getMoveControl().setWantedPosition(feet.x, feet.y, feet.z, 1.0);
        }
    }

    private boolean canDig(BlockPos pos) {
        if (pos.equals(blockedPos) && level.getGameTime() < blockedUntil) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.canEntityDestroy(level, pos, zombie);
    }

    private boolean canReachBlock(BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        Vec3 eye = zombie.getEyePosition();
        return shape.toAabbs().stream().anyMatch(box -> {
            Vec3 point = box.getCenter().add(pos.getX(), pos.getY(), pos.getZ());
            if (eye.distanceToSqr(point) > DIG_REACH_SQUARED) {
                return false;
            }
            BlockHitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, zombie));
            return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
        });
    }

    private void dig(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!pos.equals(miningPos) || state != miningState) {
            stopDigging();
            if (!EventHooks.onEntityDestroyBlock(zombie, pos, state)) {
                skipBlock(pos);
                return;
            }
            miningPos = pos;
            miningState = state;
        }

        zombie.stopInPlace();
        zombie.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 30);
        if (miningTicks++ % 6 == 0) {
            zombie.swing(InteractionHand.MAIN_HAND);
        }
        if (BlockHealth.maxHp(level, pos, state) == 0) {
            if (BlockHealth.remainingBareHandTicks(level, pos, state) == 1 && finishDig(pos, state)) {
                stopDigging();
            } else {
                skipBlock(pos);
            }
            return;
        }
        BlockHealth.HitResult result = BlockHealth.hit(level, pos, state, 1, () -> finishDig(pos, state));
        if (result == BlockHealth.HitResult.BROKEN) {
            stopDigging();
        } else if (result == BlockHealth.HitResult.REJECTED) {
            skipBlock(pos);
        }
    }

    private boolean finishDig(BlockPos pos, BlockState state) {
        return canDig(pos) && EventHooks.canEntityGrief(level, zombie)
                && EventHooks.onEntityDestroyBlock(zombie, pos, state) && level.getBlockState(pos) == state
                && level.destroyBlock(pos, !state.requiresCorrectToolForDrops(), zombie);
    }

    private void skipBlock(BlockPos pos) {
        blockedPos = pos;
        blockedUntil = level.getGameTime() + 200;
        retryRoute();
    }

    private void retryRoute() {
        resetRoute();
        nextPlan = level.getGameTime() + 4 + zombie.getRandom().nextInt(5);
    }

    private void resetRoute() {
        stopDigging();
        route = List.of();
    }

    private void stopDigging() {
        miningPos = null;
        miningState = null;
        miningTicks = 0;
    }
}
