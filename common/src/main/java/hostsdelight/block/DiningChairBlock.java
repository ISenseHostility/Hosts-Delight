package hostsdelight.block;

import hostsdelight.entity.SeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A chair. {@link #FACING} is the way the sitter looks, so the table they eat from is the block on that side. */
public class DiningChairBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final double SEAT_HEIGHT = 0.5;

    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 8, 14);
    private static final VoxelShape FACING_NORTH = Shapes.or(BASE, Block.box(2, 8, 12, 14, 18, 14));
    private static final VoxelShape FACING_SOUTH = Shapes.or(BASE, Block.box(2, 8, 2, 14, 18, 4));
    private static final VoxelShape FACING_WEST = Shapes.or(BASE, Block.box(12, 8, 2, 14, 18, 14));
    private static final VoxelShape FACING_EAST = Shapes.or(BASE, Block.box(2, 8, 2, 4, 18, 14));

    public DiningChairBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Chairs turn to the table next to them. With several to pick from, or none, the player's view decides. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        for (Direction direction : new Direction[]{look, look.getClockWise(), look.getCounterClockWise(), look.getOpposite()}) {
            if (context.getLevel().getBlockState(context.getClickedPos().relative(direction)).getBlock() instanceof SupperTableBlock) {
                return defaultBlockState().setValue(FACING, direction);
            }
        }
        return defaultBlockState().setValue(FACING, look.getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> FACING_SOUTH;
            case WEST -> FACING_WEST;
            case EAST -> FACING_EAST;
            default -> FACING_NORTH;
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return SeatEntity.sit(level, pos, player) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }
}
