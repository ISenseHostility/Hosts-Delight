package hostsdelight.guest;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What happens around a dinner that guests have to react to. The mixins report it here, only ever from the server. */
public final class GuestEvents {
    /** What teaches this mob its table manners. Null for mobs that never come to dinner. */
    @Nullable
    public static Goal tableManners(Mob mob) {
        GuestType type = GuestType.of(mob);
        return type != null ? new AttendDinnerGoal(mob, type) : mob instanceof Warden warden ? new WardenFeastGoal(warden) : null;
    }

    public static void breakTruce(Mob guest, Player player) {
        Guestbooks.strikeOff(guest, player);
        GuestState state = GuestState.of(guest);
        if (!state.isActive()) {
            return;
        }
        Dinner dinner = state.isDining() ? Dinners.at(guest.level(), state.candles()) : null;
        if (dinner != null) {
            dinner.end(EndReason.ATTACKED, player, guest.getDisplayName());
        } else {
            AttendDinnerGoal.release(guest, 0);
        }
    }

    /** Guests who burn up or lose a fight can come again. Only a player can make sure that they do not. */
    public static void buryGuest(Mob guest, DamageSource cause) {
        if (GuestType.of(guest) == null) {
            return;
        }
        if (cause.getEntity() instanceof Player) {
            Guestbooks.bury(guest);
        } else {
            Guestbooks.mourn(guest);
        }
    }

    /** Whatever a Warden would hear counts against you at its table: sneaking and wool stay as useful as ever. */
    public static void listenForNoise(ServerLevel level, Holder<GameEvent> event, Vec3 pos, GameEvent.Context context) {
        if (!Dinners.isWardenAtTable(level) || !event.is(GameEventTags.WARDEN_CAN_LISTEN)) {
            return;
        }
        Entity cause = context.sourceEntity();
        Player player = cause instanceof Player direct ? direct : cause instanceof Projectile shot && shot.getOwner() instanceof Player shooter ? shooter : null;
        if (player == null || player.isSpectator() || cause.dampensVibrations()
                || cause.isSteppingCarefully() && event.is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING)
                || context.affectedState() != null && context.affectedState().is(BlockTags.DAMPENS_VIBRATIONS)) {
            return;
        }
        Dinners.hearNoise(level, pos, player);
    }

    private GuestEvents() {
    }
}
