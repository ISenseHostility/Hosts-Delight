package hostsdelight.block;

import hostsdelight.registry.ModTags;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A table that joins up with its neighbours. Each block of it holds one plate. */
public class SupperTableBlock extends Block implements EntityBlock {
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    /** True while something is on the plate, which is also when the plate is drawn. */
    public static final BooleanProperty SET = BooleanProperty.create("set");

    /** Not in {@code SoundEvents} since Minecraft 26.4. */
    private static final SoundEvent PUT_DOWN = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.decorated_pot.place"));
    private static final SoundEvent PICK_UP = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.decorated_pot.hit"));

    public static final int DISH_SIGNAL = 7;
    public static final int GIFT_SIGNAL = 15;

    private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape LEG_NW = Block.box(1, 0, 1, 4, 13, 4);
    private static final VoxelShape LEG_NE = Block.box(12, 0, 1, 15, 13, 4);
    private static final VoxelShape LEG_SW = Block.box(1, 0, 12, 4, 13, 15);
    private static final VoxelShape LEG_SE = Block.box(12, 0, 12, 15, 13, 15);

    private final Function<BlockState, VoxelShape> shapes;

    public SupperTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false)
                .setValue(SOUTH, false).setValue(WEST, false).setValue(SET, false));
        shapes = getShapeForEachState(SupperTableBlock::shapeOf);
    }

    /** Only the outer corners of a joined table have legs. */
    private static VoxelShape shapeOf(BlockState state) {
        boolean north = state.getValue(NORTH), east = state.getValue(EAST), south = state.getValue(SOUTH), west = state.getValue(WEST);
        VoxelShape shape = TOP;
        shape = north || west ? shape : Shapes.or(shape, LEG_NW);
        shape = north || east ? shape : Shapes.or(shape, LEG_NE);
        shape = south || west ? shape : Shapes.or(shape, LEG_SW);
        return south || east ? shape : Shapes.or(shape, LEG_SE);
    }

    public static boolean isServable(ItemStack stack) {
        return stack.has(DataComponents.FOOD) || stack.is(ModTags.SERVABLE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, SET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            boolean joined = context.getLevel().getBlockState(context.getClickedPos().relative(direction)).getBlock() instanceof SupperTableBlock;
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), joined);
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return direction.getAxis().isHorizontal()
                ? state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), neighbor.getBlock() instanceof SupperTableBlock)
                : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.apply(state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupperTableBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SupperTableBlockEntity table) || !table.canPlaceItem(0, stack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            table.setDish(stack.consumeAndReturn(1, player));
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            level.playSound(null, pos, PUT_DOWN, SoundSource.BLOCKS, 0.6F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** So that redstone can tell an empty plate from a dish, and a dish from a gift. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return !(level.getBlockEntity(pos) instanceof SupperTableBlockEntity table) || table.getDish().isEmpty() ? 0 : table.hasGift() ? GIFT_SIGNAL : DISH_SIGNAL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof SupperTableBlockEntity table) || table.getDish().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, table.takeDish());
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            level.playSound(null, pos, PICK_UP, SoundSource.BLOCKS, 0.6F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }
}
