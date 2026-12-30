package hostsdelight.block;

import hostsdelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The heart of a dinner: while it burns the truce holds, and when it goes out so does everyone's good manners. */
public class CandelabraBlock extends Block implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** False once the candles have burnt down and need replacing. */
    public static final BooleanProperty CANDLES = BooleanProperty.create("candles");

    /** Not in {@code SoundEvents} since Minecraft 26.4. */
    private static final SoundEvent PLACE_CANDLES = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.candle.place"));
    private static final VoxelShape SHAPE = Shapes.or(Block.box(5, 0, 5, 11, 2, 11), Block.box(7, 2, 7, 9, 13, 9), Block.box(2, 7, 7, 14, 13, 9));

    public CandelabraBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(CANDLES, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, CANDLES);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Guests have to walk around it. Otherwise they walk into it, and never get to their chair. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CandelabraBlockEntity(pos, state);
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || !state.getValue(LIT) || type != ModBlockEntities.CANDELABRA.get() ? null
                : (BlockEntityTicker<T>) (BlockEntityTicker<CandelabraBlockEntity>) CandelabraBlockEntity::serverTick;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CandelabraBlockEntity candelabra)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!state.getValue(CANDLES) && stack.is(ItemTags.CANDLES)) {
            if (!level.isClientSide()) {
                stack.consume(1, player);
                candelabra.refill();
                level.setBlockAndUpdate(pos, state.setValue(CANDLES, true));
                level.playSound(null, pos, PLACE_CANDLES, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(CANDLES) && !state.getValue(LIT) && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE))) {
            if (!level.isClientSide()) {
                if (stack.isDamageableItem()) {
                    stack.hurtAndBreak(1, player, hand);
                } else {
                    stack.consume(1, player);
                }
                level.setBlockAndUpdate(pos, state.setValue(LIT, true));
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(LIT) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof CandelabraBlockEntity candelabra && !level.isClientSide()) {
            candelabra.goOut(true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT)) {
            for (double x : new double[]{3.0, 8.0, 13.0}) {
                double y = x == 8.0 ? 19.0 : 17.0;
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + x / 16.0, pos.getY() + y / 16.0, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + x / 16.0, pos.getY() + y / 16.0, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
                } else if (random.nextInt(6) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + x / 16.0, pos.getY() + y / 16.0, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
                }
            }
        }
    }
}
