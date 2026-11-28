package com.example.modstarter.zombie;

import com.example.modstarter.blockhealth.BlockHealth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ZombieDigRoute {
    private static final int MAX_EXPANSIONS = 480;
    private static final int WALK_PLANS_PER_LEVEL_TICK = 6;
    private static final double CONTACT_MARGIN = 1.0E-5;
    private static final Map<ServerLevel, SearchBudget> BUDGETS = new WeakHashMap<>();

    private final ServerLevel level;
    private final Zombie zombie;
    private final CollisionContext collisionContext;
    private final Predicate<BlockPos> canDig;
    private final Vec3 target;
    private final double radius;
    private final double height;
    private final double speed;
    private final Map<BlockPos, Optional<Stand>> stands = new HashMap<>();
    private final Map<BlockPos, Integer> breakTimes = new HashMap<>();

    private ZombieDigRoute(ServerLevel level, Zombie zombie, Vec3 target, Predicate<BlockPos> canDig) {
        this.level = level;
        this.zombie = zombie;
        this.collisionContext = CollisionContext.of(zombie);
        this.canDig = canDig;
        this.target = target;
        this.radius = zombie.getBbWidth() / 2.0;
        this.height = zombie.getBbHeight();
        this.speed = walkSpeed(zombie);
    }

    static boolean tryScheduleWalkPlan(ServerLevel level) {
        SearchBudget budget = budgetForTick(level);
        if (budget.walkPlans == 0) {
            return false;
        }
        budget.walkPlans--;
        return true;
    }

    static boolean hasSearchBudget(ServerLevel level) {
        return budgetForTick(level).remaining == MAX_EXPANSIONS;
    }

    private static SearchBudget budgetForTick(ServerLevel level) {
        SearchBudget budget = BUDGETS.computeIfAbsent(level, ignored -> new SearchBudget());
        if (budget.tick != level.getGameTime()) {
            budget.tick = level.getGameTime();
            budget.remaining = MAX_EXPANSIONS;
            budget.walkPlans = WALK_PLANS_PER_LEVEL_TICK;
        }
        return budget;
    }

    static List<Step> find(ServerLevel level, Zombie zombie, Vec3 target, double maxTicks, Predicate<BlockPos> canDig) {
        SearchBudget budget = budgetForTick(level);
        return new ZombieDigRoute(level, zombie, target, canDig).search(budget, maxTicks);
    }

    static double vanillaTicks(Zombie zombie, Path path) {
        double distance = 0;
        Vec3 previous = zombie.position();
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            Vec3 next = path.getEntityPosAtNode(zombie, i);
            distance += previous.distanceTo(next);
            previous = next;
        }
        return distance / walkSpeed(zombie);
    }

    static double walkSpeed(Zombie zombie) {
        // MoveControl sets both the movement input and the movement speed to this attribute.
        // Estimate steady-state travel on ordinary ground with vanilla's input damping and friction.
        double speed = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return Math.max(0.001, 0.98 * speed * speed / (1.0 - 0.6 * 0.91));
    }

    private List<Step> search(SearchBudget budget, double maxTicks) {
        Stand start = stand(BlockPos.containing(zombie.getX(), zombie.getY() - CONTACT_MARGIN, zombie.getZ()));
        if (start == null || Math.abs(zombie.getY() - start.feet().y) > 0.6) {
            return List.of();
        }

        Map<SearchKey, Double> costs = new HashMap<>();
        PriorityQueue<Visit> open = new PriorityQueue<>(Comparator.comparingDouble(Visit::estimatedTicks));
        SearchKey startKey = new SearchKey(start.support(), Set.of());
        costs.put(startKey, 0.0);
        open.add(new Visit(startKey, start, null, null, 0, heuristic(start.feet())));
        double range = zombie.getAttributeValue(Attributes.FOLLOW_RANGE);
        int expanded = 0;
        while (!open.isEmpty() && expanded < MAX_EXPANSIONS && budget.remaining > 0) {
            Visit visit = open.remove();
            if (visit.ticks() > costs.get(visit.key())) {
                continue;
            }
            if (visit.estimatedTicks() >= maxTicks) {
                break;
            }
            if (reachesTarget(visit.stand().feet())) {
                return stepsTo(visit);
            }
            expanded++;
            budget.remaining--;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos column = visit.stand().support().relative(direction);
                if (column.distToCenterSqr(start.feet().x, start.feet().y, start.feet().z) > range * range) {
                    continue;
                }
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos support = column.offset(0, dy, 0);
                    if (visit.key().removed().contains(support)) {
                        continue;
                    }
                    Stand next = stand(support);
                    if (next != null) {
                        consider(visit, next, maxTicks, costs, open);
                    }
                }
            }
        }
        return List.of();
    }

    private void consider(Visit visit, Stand next, double maxTicks, Map<SearchKey, Double> costs,
            PriorityQueue<Visit> open) {
        Vec3 from = visit.stand().feet();
        Vec3 to = next.feet();
        double rise = to.y - from.y;
        if (Math.abs(rise) > 1.0 + CONTACT_MARGIN) {
            return;
        }
        // Clear the space at the higher elevation first, then the vertical approach on a step or drop.
        AABB fromUpper = bodyAt(from.x, Math.max(from.y, to.y), from.z);
        AABB toUpper = bodyAt(to.x, Math.max(from.y, to.y), to.z);
        AABB horizontal = fromUpper.minmax(toUpper);
        AABB vertical = null;
        if (rise != 0.0) {
            Vec3 lower = rise > 0 ? from : to;
            vertical = bodyAt(lower.x, lower.y, lower.z).expandTowards(0, Math.abs(rise), 0);
        }
        AABB swept = vertical == null ? horizontal : horizontal.minmax(vertical);

        Set<BlockPos> removed = visit.key().removed();
        List<BlockPos> blockers = new ArrayList<>();
        Set<BlockPos> newlyRemoved = null;
        double ticks = visit.ticks() + from.distanceTo(to) / speed;
        if (rise > zombie.maxUpStep()) {
            ticks += 4;
        }
        double estimate = heuristic(to);
        if (ticks + estimate >= maxTicks) {
            return;
        }
        // Keep the lower step's floor out of the horizontal sweep when climbing.
        for (BlockPos mutable : BlockPos.betweenClosed(
                Mth.floor(swept.minX), Mth.floor(swept.minY) - 1, Mth.floor(swept.minZ),
                Mth.floor(swept.maxX), Mth.floor(swept.maxY), Mth.floor(swept.maxZ))) {
            if (removed.contains(mutable) || newlyRemoved != null && newlyRemoved.contains(mutable)) {
                continue;
            }
            if (!level.isLoaded(mutable) || !level.isInWorldBounds(mutable) || !level.getWorldBorder().isWithinBounds(mutable)) {
                return;
            }
            BlockState state = level.getBlockState(mutable);
            if (mutable.getY() >= Mth.floor(Math.min(from.y, to.y)) && isHazard(state)) {
                return;
            }
            if (!intersects(state, mutable, horizontal) && (vertical == null || !intersects(state, mutable, vertical))) {
                continue;
            }

            if (mutable.equals(visit.stand().support()) || mutable.equals(next.support())) {
                return;
            }
            BlockPos blocker = mutable.immutable();
            int breaking = breakTimes.computeIfAbsent(blocker,
                    pos -> canDig.test(pos) ? BlockHealth.remainingBareHandTicks(level, pos, state) : 0);
            if (breaking == 0 || (ticks += breaking) + estimate >= maxTicks) {
                return;
            }
            blockers.add(blocker);
            if (newlyRemoved == null) {
                newlyRemoved = new HashSet<>();
            }
            newlyRemoved.add(blocker);
            if (state.getBlock() instanceof DoorBlock) {
                BlockPos otherHalf = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                        ? blocker.above() : blocker.below();
                if (otherHalf.equals(visit.stand().support()) || otherHalf.equals(next.support())) {
                    return;
                }
                newlyRemoved.add(otherHalf);
            }
        }

        if (newlyRemoved != null) {
            newlyRemoved.addAll(removed);
            removed = Set.copyOf(newlyRemoved);
        }
        SearchKey key = new SearchKey(next.support(), removed);
        if (ticks < costs.getOrDefault(key, Double.POSITIVE_INFINITY)) {
            costs.put(key, ticks);
            open.add(new Visit(key, next, visit, new Step(next.feet(), blockers), ticks, ticks + estimate));
        }
    }

    private boolean intersects(BlockState state, BlockPos pos, AABB bounds) {
        if (state.isAir()) {
            return false;
        }
        for (AABB box : state.getCollisionShape(level, pos, collisionContext).toAabbs()) {
            if (box.move(pos).intersects(bounds)) {
                return true;
            }
        }
        return false;
    }

    private Stand stand(BlockPos support) {
        return stands.computeIfAbsent(support, pos -> Optional.ofNullable(findSurface(pos))).orElse(null);
    }

    private Stand findSurface(BlockPos support) {
        if (!level.isLoaded(support) || !level.isInWorldBounds(support) || !level.getWorldBorder().isWithinBounds(support)) {
            return null;
        }
        BlockState state = level.getBlockState(support);
        if (state.isAir() || isHazard(state)) {
            return null;
        }
        VoxelShape shape = state.getCollisionShape(level, support, collisionContext);
        double top = 0;
        for (AABB box : shape.toAabbs()) {
            if (box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5) {
                top = Math.max(top, box.maxY);
            }
        }
        return top > 0 && top <= 1
                ? new Stand(support, Vec3.atBottomCenterOf(support).add(0, top, 0)) : null;
    }

    private static boolean isHazard(BlockState state) {
        return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(Blocks.CACTUS)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(BlockTags.CAMPFIRES);
    }

    private AABB bodyAt(double x, double y, double z) {
        return new AABB(x - radius, y + CONTACT_MARGIN, z - radius,
                x + radius, y + height - CONTACT_MARGIN, z + radius);
    }

    private boolean reachesTarget(Vec3 feet) {
        return Mth.floor(feet.x) == Mth.floor(target.x)
                && Mth.floor(feet.z) == Mth.floor(target.z) && Math.abs(feet.y - target.y) <= 0.6;
    }

    private double heuristic(Vec3 feet) {
        return (Math.abs(Mth.floor(feet.x) - Mth.floor(target.x))
                + Math.abs(Mth.floor(feet.z) - Mth.floor(target.z))) / speed;
    }

    private static List<Step> stepsTo(Visit visit) {
        List<Step> steps = new ArrayList<>();
        while (visit.step() != null) {
            steps.add(visit.step());
            visit = visit.parent();
        }
        Collections.reverse(steps);
        return steps;
    }

    record Step(Vec3 feet, List<BlockPos> blockers) {}

    private record Stand(BlockPos support, Vec3 feet) {}

    private record SearchKey(BlockPos support, Set<BlockPos> removed) {}

    private record Visit(SearchKey key, Stand stand, Visit parent, Step step, double ticks, double estimatedTicks) {}

    private static final class SearchBudget {
        private long tick = Long.MIN_VALUE;
        private int remaining;
        private int walkPlans;
    }
}
