package hostsdelight.guest;

import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.compat.Vanilla;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Every dinner being held right now, and the rules of the truce. Server side only. */
public final class Dinners {
    private static final int BELL_REACH = 10;
    private static final Map<ResourceKey<Level>, Map<BlockPos, Dinner>> ACTIVE = new HashMap<>();

    public static void clear() {
        ACTIVE.clear();
    }

    public static void add(Dinner dinner) {
        ACTIVE.computeIfAbsent(dinner.level().dimension(), key -> new HashMap<>()).put(dinner.candles(), dinner);
    }

    public static void remove(Dinner dinner) {
        Map<BlockPos, Dinner> inLevel = ACTIVE.get(dinner.level().dimension());
        if (inLevel != null) {
            inLevel.remove(dinner.candles(), dinner);
        }
    }

    @Nullable
    public static Dinner at(Level level, BlockPos candles) {
        return in(level).stream().filter(dinner -> dinner.candles().equals(candles)).findFirst().orElse(null);
    }

    private static Collection<Dinner> in(Level level) {
        Map<BlockPos, Dinner> inLevel = ACTIVE.get(level.dimension());
        return inLevel == null ? List.of() : inLevel.values();
    }

    public static RingResult ring(ServerLevel level, BlockPos bell, Player host) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return RingResult.PEACEFUL;
        }
        if (!level.isDarkOutside()) {
            return RingResult.NOT_NIGHT;
        }
        CandelabraBlockEntity candelabra = findCandelabra(level, bell);
        if (candelabra == null) {
            return RingResult.NO_CANDLES;
        }
        if (candelabra.getDinner() != null) {
            return RingResult.ALREADY_SERVING;
        }
        if (WardenFeast.isHeldAt(level, candelabra.getBlockPos())) {
            if (WardenFeast.countDishes(level, candelabra.getBlockPos()) < WardenFeast.DISHES) {
                return RingResult.NEEDS_FEAST;
            }
            if (WardenFeast.hasHostedTonight(host)) {
                return RingResult.WARDEN_FULL;
            }
        } else if (!Dinner.hasServedChair(level, candelabra.getBlockPos())) {
            return RingResult.NO_DISHES;
        }
        candelabra.startDinner(host.getUUID(), false);
        return RingResult.STARTED;
    }

    @Nullable
    private static CandelabraBlockEntity findCandelabra(ServerLevel level, BlockPos bell) {
        for (BlockPos pos : Vanilla.around(bell, BELL_REACH, 3)) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CandelabraBlock && state.getValue(CandelabraBlock.LIT)
                    && level.getBlockEntity(pos) instanceof CandelabraBlockEntity candelabra) {
                return candelabra;
            }
        }
        return null;
    }

    static boolean isWardenAtTable(ServerLevel level) {
        return in(level).stream().anyMatch(dinner -> dinner instanceof WardenFeast);
    }

    static void hearNoise(ServerLevel level, Vec3 pos, Player culprit) {
        for (Dinner dinner : List.copyOf(in(level))) {
            if (dinner instanceof WardenFeast feast) {
                feast.hear(pos, culprit);
            }
        }
    }

    /** Counts the nights, so that things can happen once in each. */
    static long tonight(Level level) {
        return level.getOverworldClockTime() / 24000L;
    }

    /** Whether good manners stop {@code attacker} from going after {@code target}. */
    public static boolean forbidsAttack(Mob attacker, LivingEntity target) {
        GuestState state = GuestState.of(attacker);
        if (state.isActive() || GuestState.of(target).isActive()) {
            return true;
        }
        if (state.calmUntil() > attacker.level().getGameTime() && attacker.getLastHurtByMob() != target) {
            return true;
        }
        if (target instanceof Player player && Guestbooks.isRegularOf(attacker, player.getUUID())) {
            return true;
        }
        for (Dinner dinner : in(attacker.level())) {
            if (dinner.covers(attacker) || dinner.covers(target)) {
                return true;
            }
        }
        return false;
    }

    private Dinners() {
    }
}
