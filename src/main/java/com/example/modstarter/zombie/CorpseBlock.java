package com.example.modstarter.zombie;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class CorpseBlock extends Block implements Fallable {
    static final MapCodec<CorpseBlock> CODEC = simpleCodec(CorpseBlock::new);
    static final int FULL_SIZE = 3;
    static final IntegerProperty SIZE = IntegerProperty.create("size", 1, FULL_SIZE);
    private static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    private static final BooleanProperty EAST = BlockStateProperties.EAST;
    private static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    private static final BooleanProperty WEST = BlockStateProperties.WEST;
    private static final BooleanProperty COVERED = BooleanProperty.create("covered");
    private static final BooleanProperty ON_CORPSE = BooleanProperty.create("on_corpse");
    private static final int SETTLING_DELAY = 2;
    private static final VoxelShape[] SMALL_SHAPES = makeShapes(4, 5);
    private static final VoxelShape[] MEDIUM_SHAPES = makeShapes(2, 10);

    CorpseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIZE, 2)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(COVERED, false).setValue(ON_CORPSE, false));
    }

    @Override
    protected MapCodec<CorpseBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE, NORTH, EAST, SOUTH, WEST, COVERED, ON_CORPSE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = context.getItemInHand().getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .apply(defaultBlockState());
        return withConnections(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!level.isClientSide()
                && (!state.canSurvive(level, pos) || state != withConnections(state, level, pos))) {
            level.scheduleTick(pos, this, SETTLING_DELAY);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!state.canSurvive(level, pos)) {
            level.scheduleTick(pos, this, SETTLING_DELAY);
        }
        return switch (direction) {
            case NORTH, EAST, SOUTH, WEST -> state.setValue(connection(direction), neighbor.is(this));
            case UP -> state.setValue(COVERED, state.getValue(SIZE) == FULL_SIZE && neighbor.is(this));
            case DOWN -> state.setValue(ON_CORPSE, isFullCorpse(neighbor));
        };
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState connected = withConnections(state, level, pos);
        if (connected != state) {
            level.setBlock(pos, connected, Block.UPDATE_ALL);
        }
        if (!connected.canSurvive(level, pos) && !CorpsePile.startFalling(level, pos, connected)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    public void onBrokenAfterFall(Level level, BlockPos pos, FallingBlockEntity falling) {
        if (level instanceof ServerLevel server) {
            CorpsePile.land(server, pos, falling);
        }
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(SIZE)) {
            case 1 -> SMALL_SHAPES[connectionMask(state)];
            case 2 -> MEDIUM_SHAPES[connectionMask(state)];
            default -> Shapes.block();
        };
    }

    BlockState withConnections(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            ChunkAccess chunk = level.getChunk(SectionPos.blockToSectionCoord(neighbor.getX()),
                    SectionPos.blockToSectionCoord(neighbor.getZ()), ChunkStatus.FULL, false);
            if (chunk != null) {
                state = state.setValue(connection(direction), chunk.getBlockState(neighbor).is(this));
            }
        }
        boolean covered = state.getValue(SIZE) == FULL_SIZE && level.getBlockState(pos.above()).is(this);
        return state.setValue(COVERED, covered)
                .setValue(ON_CORPSE, isFullCorpse(level.getBlockState(pos.below())));
    }

    private boolean isFullCorpse(BlockState state) {
        return state.is(this) && state.getValue(SIZE) == FULL_SIZE;
    }

    private static BooleanProperty connection(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> throw new IllegalArgumentException("Not a horizontal corpse connection: " + direction);
        };
    }

    private static int connectionMask(BlockState state) {
        return (state.getValue(NORTH) ? 1 : 0) | (state.getValue(EAST) ? 2 : 0)
                | (state.getValue(SOUTH) ? 4 : 0) | (state.getValue(WEST) ? 8 : 0);
    }

    private static VoxelShape[] makeShapes(double inset, double height) {
        VoxelShape[] shapes = new VoxelShape[16];
        VoxelShape original = box(inset, 0, inset, 16 - inset, height, 16 - inset);
        // Widen only the solid part of the model along connected edges.
        double inner = inset + (16 - 2 * inset) * 0.15;
        for (int mask = 0; mask < shapes.length; mask++) {
            shapes[mask] = Shapes.or(original, box(
                    (mask & 8) != 0 ? 0 : inner, 0, (mask & 1) != 0 ? 0 : inner,
                    (mask & 2) != 0 ? 16 : 16 - inner, height, (mask & 4) != 0 ? 16 : 16 - inner));
        }
        return shapes;
    }
}
