package com.example.modstarter.zombie;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class CorpsePile {
    private static final int SEARCH_RADIUS = 2;
    private static final int STACK_SCAN_LIMIT = 4;
    private static final double MAX_STEP = 1.0;

    private CorpsePile() {}

    static void addLargeCorpses(ServerLevel level, Zombie zombie, CorpseBlock corpse, int count) {
        BlockPos origin = zombie.blockPosition();
        BlockState large = corpse.defaultBlockState().setValue(CorpseBlock.SIZE, CorpseBlock.FULL_SIZE);
        Placement atFeet = findPlacement(level, origin, corpse, false);
        boolean placedAtFeet = atFeet != null && place(level, zombie, atFeet, corpse, large, true);
        int remaining = count - (placedAtFeet ? 1 : 0);
        if (remaining == 0) {
            return;
        }

        List<Placement> placements = new ArrayList<>();
        for (BlockPos column : BlockPos.withinManhattan(origin, SEARCH_RADIUS, 0, SEARCH_RADIUS)) {
            if (column.equals(origin)) {
                continue;
            }
            Placement placement = findPlacement(level, column.immutable(), corpse, false);
            if (placement != null) {
                placements.add(placement);
            }
        }

        // Grow a nearby stack if the column at the feet couldn't take the first piece.
        if (!placedAtFeet) {
            Placement raised = placements.stream()
                    .filter(Placement::onPile)
                    .filter(placement -> hasApproach(level, zombie, placement, corpse))
                    .filter(placement -> isUnobstructed(level, zombie, placement.pos(), large))
                    .max(Comparator.comparingDouble(Placement::currentTop)
                            .thenComparingInt(placement -> -placement.pos().distManhattan(origin)))
                    .orElse(null);
            if (raised != null && place(level, zombie, raised, corpse, large, false)) {
                placements.remove(raised);
                remaining--;
            }
        }

        placements.sort(Comparator.comparingDouble(Placement::currentTop)
                .thenComparingInt(placement -> placement.pos().distManhattan(origin)));
        for (Placement placement : placements) {
            if (remaining == 0) {
                break;
            }
            if (place(level, zombie, placement, corpse, large, false)) {
                remaining--;
            }
        }
    }

    static void scatterLargeCorpses(ServerLevel level, Zombie zombie, CorpseBlock corpse, int count) {
        BlockPos origin = zombie.blockPosition();
        BlockState state = corpse.defaultBlockState().setValue(CorpseBlock.SIZE, CorpseBlock.FULL_SIZE);
        List<BlockPos> columns = new ArrayList<>();
        for (BlockPos pos : BlockPos.withinManhattan(origin, SEARCH_RADIUS, 0, SEARCH_RADIUS)) {
            if (pos.distManhattan(origin) <= SEARCH_RADIUS) {
                columns.add(pos.immutable());
            }
        }
        Util.shuffle(columns, zombie.getRandom());
        // Start around the body, then use the center or the outer ring.
        columns.sort(Comparator.comparingInt(pos -> Math.abs(pos.distManhattan(origin) - 1)));

        for (boolean onPile : new boolean[]{false, true}) {
            for (BlockPos column : columns) {
                Placement placement = findPlacement(level, column, corpse, false, level.getHeight());
                if (placement == null || placement.onPile() != onPile) {
                    continue;
                }
                BlockPos pos = placement.pos();
                if (placeCorpse(level, zombie, pos, state, true) && --count == 0) {
                    return;
                }
            }
        }
    }

    private static Placement findPlacement(ServerLevel level, BlockPos column, CorpseBlock corpse, boolean forFoothold) {
        return findPlacement(level, column, corpse, forFoothold, STACK_SCAN_LIMIT);
    }

    private static Placement findPlacement(ServerLevel level, BlockPos column, CorpseBlock corpse, boolean forFoothold,
            int scanLimit) {
        Placement placement = findPlacementAt(level, column, corpse, forFoothold, scanLimit);
        if (placement == null) {
            placement = findPlacementAt(level, column.below(), corpse, forFoothold, scanLimit);
        }
        return placement != null ? placement : findPlacementAt(level, column.above(), corpse, forFoothold, scanLimit);
    }

    private static Placement findPlacementAt(ServerLevel level, BlockPos start, CorpseBlock corpse, boolean forFoothold,
            int scanLimit) {
        BlockPos pos = start;
        for (int depth = 0; depth <= scanLimit && level.isLoaded(pos) && level.isInWorldBounds(pos); depth++) {
            BlockState current = level.getBlockState(pos);
            if (current.is(corpse)) {
                if (current.getValue(CorpseBlock.SIZE) < CorpseBlock.FULL_SIZE) {
                    return forFoothold ? new Placement(pos, top(level, pos, current), true) : null;
                }
                pos = pos.above();
                continue;
            }
            if (!current.isAir() || !level.isLoaded(pos.below())) {
                return null;
            }
            BlockState support = level.getBlockState(pos.below());
            if (!support.isFaceSturdy(level, pos.below(), Direction.UP)) {
                return null;
            }
            return new Placement(pos, pos.getY(), support.is(corpse));
        }
        return null;
    }

    private static boolean hasApproach(ServerLevel level, Zombie zombie, Placement placement, CorpseBlock corpse) {
        double newTop = placement.pos().getY() + 1.0;
        if (!placement.onPile() || newTop <= zombie.getY() + MAX_STEP) {
            return true;
        }
        BlockPos atFeet = placement.pos().atY(zombie.blockPosition().getY());
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Placement foothold = findPlacement(level, atFeet.relative(direction), corpse, true);
            if (foothold != null) {
                double rise = newTop - foothold.currentTop();
                if (rise > 0 && rise <= MAX_STEP) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean place(ServerLevel level, Zombie zombie, Placement placement, CorpseBlock corpse,
            BlockState state, boolean atFeet) {
        return hasApproach(level, zombie, placement, corpse)
                && placeCorpse(level, zombie, placement.pos(), state, atFeet);
    }

    private static boolean placeCorpse(ServerLevel level, Zombie zombie, BlockPos pos, BlockState state,
            boolean liftZombies) {
        if (!isEmptyCell(level, pos)) {
            return false;
        }
        VoxelShape shape = placementShape(level, pos, state);
        if (!liftZombies) {
            return level.isUnobstructed(zombie, shape) && setCorpse(level, pos, state);
        }

        List<Lift> lifts = planLifts(level, zombie, shape);
        if (lifts == null || !setCorpse(level, pos, state)) {
            return false;
        }
        for (Lift lift : lifts) {
            Zombie lifted = lift.zombie();
            lifted.setPos(lifted.getX(), lift.y(), lifted.getZ());
        }
        return true;
    }

    private static List<Lift> planLifts(ServerLevel level, Zombie deceased, VoxelShape shape) {
        List<Lift> lifts = new ArrayList<>();
        List<AABB> parts = shape.toAabbs();
        for (Entity entity : level.getEntities(deceased, shape.bounds())) {
            if (entity.isRemoved() || entity.isSpectator()) {
                continue;
            }
            AABB bounds = entity.getBoundingBox();
            if (!Shapes.joinIsNotEmpty(shape, Shapes.create(bounds), BooleanOp.AND)) {
                continue;
            }
            if (!(entity instanceof Zombie zombie)) {
                if (entity.blocksBuilding || entity instanceof Player) {
                    return null;
                }
                continue;
            }
            if (!zombie.isAlive()) {
                continue;
            }
            if (zombie.isPassenger() || zombie.isVehicle()) {
                return null;
            }

            double feetY = bounds.minY;
            for (AABB part : parts) {
                if (part.intersects(bounds.minX, part.minY, bounds.minZ, bounds.maxX, part.maxY, bounds.maxZ)) {
                    feetY = Math.max(feetY, part.maxY);
                }
            }
            double rise = feetY - bounds.minY;
            if (level.getBlockCollisions(zombie, bounds.expandTowards(0, rise, 0)).iterator().hasNext()) {
                return null;
            }
            lifts.add(new Lift(zombie, zombie.getY() + rise));
        }
        return lifts;
    }

    static boolean mergeByHand(ServerLevel level, BlockPos pos, BlockState current, int pieceSize) {
        return mergeAt(level, null, pos, current, pieceSize);
    }

    private static boolean mergeAt(ServerLevel level, Entity excluded, BlockPos pos, BlockState current, int pieceSize) {
        Growth growth = grow(current, pieceSize);
        return growth.base().canSurvive(level, pos)
                && isUnobstructed(level, excluded, pos, growth.base())
                && (growth.upper() == null || canPlaceInAir(level, excluded, pos.above(), growth.upper()))
                && applyGrowth(level, pos, growth);
    }

    static boolean startFalling(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState detached = state.getBlock().defaultBlockState().setValue(CorpseBlock.SIZE,
                state.getValue(CorpseBlock.SIZE));
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, detached);
        if (level.getEntity(falling.getUUID()) == falling) {
            return true;
        }
        if (level.isEmptyBlock(pos)) {
            setCorpse(level, pos, state);
        }
        return false;
    }

    static void land(ServerLevel level, BlockPos impact, FallingBlockEntity falling) {
        BlockState state = falling.getBlockState();
        if (!level.isLoaded(impact) || !level.isInWorldBounds(impact)) {
            return;
        }
        BlockState atImpact = level.getBlockState(impact);
        BlockPos basePos = atImpact.is(state.getBlock()) ? impact : impact.below();
        BlockState base = level.getBlockState(basePos);
        int size = state.getValue(CorpseBlock.SIZE);
        if (base.is(state.getBlock()) && base.getValue(CorpseBlock.SIZE) < CorpseBlock.FULL_SIZE) {
            if (mergeAt(level, falling, basePos, base, size)) {
                playLandingSound(level, basePos);
                return;
            }
        } else {
            BlockPos landing = atImpact.is(state.getBlock()) ? impact.above() : impact;
            if (level.isLoaded(landing) && level.isInWorldBounds(landing)
                    && level.getBlockState(landing).canBeReplaced() && state.canSurvive(level, landing)
                    && isUnobstructed(level, falling, landing, state) && setCorpse(level, landing, state)) {
                playLandingSound(level, landing);
                return;
            }
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            Block.popResource(level, impact, ZombiePrototype.createCorpseStack(size));
        }
    }

    private static void playLandingSound(ServerLevel level, BlockPos pos) {
        var sound = level.getBlockState(pos).getSoundType(level, pos, null);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
    }

    private static Growth grow(BlockState current, int pieceSize) {
        int total = current.getValue(CorpseBlock.SIZE) + pieceSize;
        BlockState base = current.setValue(CorpseBlock.SIZE, Math.min(CorpseBlock.FULL_SIZE, total));
        BlockState upper = total > CorpseBlock.FULL_SIZE
                ? current.setValue(CorpseBlock.SIZE, total - CorpseBlock.FULL_SIZE)
                : null;
        return new Growth(base, upper);
    }

    private static boolean applyGrowth(ServerLevel level, BlockPos pos, Growth growth) {
        BlockState previous = level.getBlockState(pos);
        if (!setCorpse(level, pos, growth.base())) {
            return false;
        }
        if (growth.upper() == null || setCorpse(level, pos.above(), growth.upper())) {
            return true;
        }
        setCorpse(level, pos, previous);
        return false;
    }

    private static boolean setCorpse(ServerLevel level, BlockPos pos, BlockState state) {
        CorpseBlock corpse = (CorpseBlock) state.getBlock();
        return level.setBlock(pos, corpse.withConnections(state, level, pos), Block.UPDATE_ALL);
    }

    private static boolean canPlaceInAir(ServerLevel level, Entity excluded, BlockPos pos, BlockState state) {
        return isEmptyCell(level, pos) && isUnobstructed(level, excluded, pos, state);
    }

    private static boolean isEmptyCell(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.isInWorldBounds(pos) && level.isEmptyBlock(pos);
    }

    private static boolean isUnobstructed(ServerLevel level, Entity excluded, BlockPos pos, BlockState state) {
        return level.isUnobstructed(excluded, placementShape(level, pos, state));
    }

    private static VoxelShape placementShape(ServerLevel level, BlockPos pos, BlockState state) {
        CorpseBlock corpse = (CorpseBlock) state.getBlock();
        return corpse.withConnections(state, level, pos)
                .getCollisionShape(level, pos)
                .move(pos.getX(), pos.getY(), pos.getZ());
    }

    private static double top(ServerLevel level, BlockPos pos, BlockState state) {
        return pos.getY() + state.getCollisionShape(level, pos).max(Axis.Y);
    }

    private record Growth(BlockState base, BlockState upper) {}

    private record Lift(Zombie zombie, double y) {}

    private record Placement(BlockPos pos, double currentTop, boolean onPile) {}
}
