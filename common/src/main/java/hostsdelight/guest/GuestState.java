package hostsdelight.guest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import hostsdelight.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;

/**
 * How a mob's evening is going. Saved with the mob, so dinners survive leaving and rejoining the world.
 *
 * @param candles   the candelabra of the dinner this mob is or was at
 * @param chair     the chair kept for this mob
 * @param calmUntil game time until which a well-fed mob leaves everyone alone
 */
public record GuestState(Phase phase, BlockPos candles, BlockPos chair, long calmUntil) {
    public static final GuestState NONE = new GuestState(Phase.IDLE, BlockPos.ZERO, BlockPos.ZERO, 0L);

    public static final Codec<GuestState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StringRepresentable.fromEnum(Phase::values).fieldOf("phase").forGetter(GuestState::phase),
            BlockPos.CODEC.fieldOf("candles").forGetter(GuestState::candles),
            BlockPos.CODEC.fieldOf("chair").forGetter(GuestState::chair),
            Codec.LONG.fieldOf("calm_until").forGetter(GuestState::calmUntil)
    ).apply(instance, GuestState::new));

    public static GuestState of(Entity entity) {
        return entity.getExistingData(ModAttachments.GUEST).orElse(NONE);
    }

    public static GuestState invited(BlockPos candles, BlockPos chair) {
        return new GuestState(Phase.INVITED, candles, chair, 0L);
    }

    public static GuestState calm(long until) {
        return new GuestState(Phase.IDLE, BlockPos.ZERO, BlockPos.ZERO, until);
    }

    public GuestState with(Phase newPhase) {
        return new GuestState(newPhase, candles, chair, calmUntil);
    }

    public void applyTo(Entity entity) {
        entity.setData(ModAttachments.GUEST, this);
    }

    /** Busy with dinner in some way, from hearing the bell to walking off full. */
    public boolean isActive() {
        return phase != Phase.IDLE;
    }

    /** Still owed a meal, and so still bound by the truce. */
    public boolean isDining() {
        return phase == Phase.INVITED || phase == Phase.SEATED;
    }

    public enum Phase implements StringRepresentable {
        IDLE("idle"), INVITED("invited"), SEATED("seated"), LEAVING("leaving"), TENDING("tending");

        private final String name;

        Phase(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
