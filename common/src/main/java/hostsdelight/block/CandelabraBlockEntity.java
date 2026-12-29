package hostsdelight.block;

import hostsdelight.HostsConfig;
import hostsdelight.guest.Dinner;
import hostsdelight.guest.Dinners;
import hostsdelight.guest.EndReason;
import hostsdelight.guest.WardenFeast;
import hostsdelight.registry.ModBlockEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Burns down the candles and runs the dinner held around them. */
public class CandelabraBlockEntity extends BlockEntity {
    /** Ticks burnt so far, counted up so that changing the config also affects candles already in use. */
    private int burnt;
    @Nullable
    private Dinner dinner;
    /** Host of a dinner that was in progress when the chunk was saved. It resumes on the first tick after loading. */
    @Nullable
    private UUID resumeFor;

    public CandelabraBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CANDELABRA.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CandelabraBlockEntity candelabra) {
        if (candelabra.resumeFor != null) {
            candelabra.startDinner(candelabra.resumeFor, true);
        }
        candelabra.burnt++;
        if (candelabra.burnt % 100 == 0) {
            candelabra.setChanged();
        }
        if (candelabra.burnt >= HostsConfig.CANDLE_SECONDS.get() * 20) {
            candelabra.goOut(false);
        } else if (candelabra.dinner != null) {
            candelabra.dinner.tick();
        }
    }

    @Nullable
    public Dinner getDinner() {
        return dinner;
    }

    /** @param resumed true when picking up a dinner that was going on before the chunk was unloaded */
    public void startDinner(UUID host, boolean resumed) {
        resumeFor = null;
        if (level instanceof ServerLevel serverLevel) {
            dinner = WardenFeast.isHeldAt(serverLevel, worldPosition)
                    ? new WardenFeast(serverLevel, worldPosition, host, this, resumed)
                    : new Dinner(serverLevel, worldPosition, host, this);
            Dinners.add(dinner);
            setChanged();
        }
    }

    /** Ends the dinner if there is one. Safe to call at any time. */
    public void endDinner(EndReason reason, @Nullable LivingEntity offender, Object... messageArgs) {
        if (dinner != null) {
            Dinner ending = dinner;
            dinner = null;
            Dinners.remove(ending);
            ending.finish(reason, offender, messageArgs);
            setChanged();
        }
    }

    public void refill() {
        burnt = 0;
        setChanged();
    }

    /** Puts out the flames. Candles snuffed by hand can be lit again; ones that burnt down need replacing. */
    public void goOut(boolean snuffed) {
        if (level == null) {
            return;
        }
        // Ask the level rather than the cached state: when the block has just been broken there is nothing left to put out.
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof CandelabraBlock && state.getValue(CandelabraBlock.LIT)) {
            level.setBlockAndUpdate(worldPosition, state.setValue(CandelabraBlock.LIT, false).setValue(CandelabraBlock.CANDLES, snuffed));
            level.playSound(null, worldPosition, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 1.0F);
        }
        endDinner(EndReason.CANDLES_OUT, null);
    }

    public void setBurnt(int ticks) {
        burnt = ticks;
        setChanged();
    }

    /** The block is gone, and with it the dinner. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        endDinner(EndReason.CANDLES_OUT, null);
    }

    /** Called when the chunk unloads as well as when the block goes, so this only forgets the dinner and never ends it. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (dinner != null) {
            Dinners.remove(dinner);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Burnt", burnt);
        output.storeNullable("DinnerHost", UUIDUtil.CODEC, dinner != null ? dinner.host() : resumeFor);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        burnt = input.getIntOr("Burnt", 0);
        resumeFor = input.read("DinnerHost", UUIDUtil.CODEC).orElse(null);
    }
}
