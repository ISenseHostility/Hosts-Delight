package hostsdelight.guest;

import hostsdelight.HostsDelight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = HostsDelight.MOD_ID)
public final class GuestEvents {
    @SubscribeEvent
    static void teachTableManners(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob) {
            GuestType type = GuestType.of(mob);
            if (type != null) {
                mob.goalSelector.addGoal(0, new AttendDinnerGoal(mob, type));
            } else if (mob instanceof Warden warden) {
                warden.goalSelector.addGoal(0, new WardenFeastGoal(warden));
            }
        }
    }

    @SubscribeEvent
    static void keepTruce(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide
                && event.getNewAboutToBeSetTarget() != null && Dinners.forbidsAttack(mob, event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void breakTruce(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob guest) || guest.level().isClientSide || !(event.getSource().getEntity() instanceof Player player)) {
            return;
        }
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
    @SubscribeEvent
    static void buryGuests(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob guest && !guest.level().isClientSide && GuestType.of(guest) != null) {
            if (event.getSource().getEntity() instanceof Player) {
                Guestbooks.bury(guest);
            } else {
                Guestbooks.mourn(guest);
            }
        }
    }

    /** Whatever a Warden would hear counts against you at its table: sneaking and wool stay as useful as ever. */
    @SubscribeEvent
    static void listenForNoise(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Dinners.isWardenAtTable(level) || !event.getVanillaEvent().is(GameEventTags.WARDEN_CAN_LISTEN)) {
            return;
        }
        Entity cause = event.getCause();
        Player player = cause instanceof Player direct ? direct : cause instanceof Projectile shot && shot.getOwner() instanceof Player shooter ? shooter : null;
        if (player == null || player.isSpectator() || cause.dampensVibrations()
                || cause.isSteppingCarefully() && event.getVanillaEvent().is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING)
                || event.getContext().affectedState() != null && event.getContext().affectedState().is(BlockTags.DAMPENS_VIBRATIONS)) {
            return;
        }
        Dinners.hearNoise(level, event.getEventPosition(), player);
    }

    @SubscribeEvent
    static void keepGuestsAround(MobDespawnEvent event) {
        if (GuestState.of(event.getEntity()).isActive()) {
            event.setResult(MobDespawnEvent.Result.DENY);
        }
    }

    @SubscribeEvent
    static void mindTheSeedlings(BlockEvent.FarmlandTrampleEvent event) {
        if (GuestState.of(event.getEntity()).isActive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void forgetDinners(ServerStoppedEvent event) {
        Dinners.clear();
    }

    private GuestEvents() {
    }
}
