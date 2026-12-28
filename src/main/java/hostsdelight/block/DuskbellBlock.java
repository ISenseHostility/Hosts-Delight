package hostsdelight.block;

import com.mojang.serialization.MapCodec;
import hostsdelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

/** A crop for those who stay up: it grows under the night sky, and its flowers can only be picked while they are open. */
public class DuskbellBlock extends CropBlock {
    public static final MapCodec<DuskbellBlock> CODEC = simpleCodec(DuskbellBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_5;
    /** Only ever true for a plant in bloom. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final int LIGHT = 7;

    private static final int MAX_AGE = 5;
    /** What is left of a plant after picking its flowers. */
    private static final int AGE_AFTER_PICKING = 2;
    /** Plants in bloom look at the sky this often, give or take, so that a field does not open all at once. */
    private static final int LOOK_UP_INTERVAL = 40;
    private static final VoxelShape[] SHAPES = {
            Block.box(0, 0, 0, 16, 3, 16), Block.box(0, 0, 0, 16, 5, 16), Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 0, 0, 16, 11, 16), Block.box(0, 0, 0, 16, 14, 16), Block.box(0, 0, 0, 16, 15, 16)};

    public DuskbellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(OPEN, false));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, OPEN);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return AGE;
    }

    @Override
    public int getMaxAge() {
        return MAX_AGE;
    }

    @Override
    protected int getBonemealAgeIncrease(Level level) {
        return 1;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return ModItems.DUSKBELL_SEEDS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getAge(state)];
    }

    // ---- Growing ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** Twice as fast under a full moon as without one. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isMaxAge(state)) {
            lookUpSoon(level, pos); // In case something placed the plant without telling it.
            return;
        }
        if (!level.isAreaLoaded(pos, 1) || !level.isNight() || !level.canSeeSky(pos)) {
            return;
        }
        float speed = getGrowthSpeed(state, level, pos) * (1.0F + level.getMoonBrightness());
        if (CommonHooks.canCropGrow(level, pos, state, random.nextInt((int) (25.0F / speed) + 1) == 0)) {
            level.setBlock(pos, getStateForAge(getAge(state) + 1), Block.UPDATE_CLIENTS);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    // ---- Opening and closing ----

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (isMaxAge(state)) {
            lookUpSoon(level, pos);
        }
    }

    private void lookUpSoon(Level level, BlockPos pos) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, LOOK_UP_INTERVAL + level.random.nextInt(LOOK_UP_INTERVAL));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isMaxAge(state)) {
            return;
        }
        boolean open = level.isNight();
        if (open != state.getValue(OPEN)) {
            level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            if (open) {
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4F, 1.2F + random.nextFloat() * 0.4F);
            }
        }
        lookUpSoon(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN) && random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 0.7, pos.getZ() + random.nextDouble(), 0.0, 0.01, 0.0);
        }
    }

    // ---- Picking ----

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isMaxAge(state)) {
            return InteractionResult.PASS;
        }
        if (!state.getValue(OPEN)) {
            if (!player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            player.displayClientMessage(Component.translatable("block.hostsdelight.duskbells.closed"), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            popResource(level, pos, new ItemStack(ModItems.DUSKBELL.get(), 1 + level.random.nextInt(2)));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.8F + level.random.nextFloat() * 0.4F);
            BlockState picked = getStateForAge(AGE_AFTER_PICKING);
            level.setBlock(pos, picked, Block.UPDATE_CLIENTS);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, picked));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
