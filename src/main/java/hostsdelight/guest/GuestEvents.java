package hostsdelight.guest;

import hostsdelight.HostsDelight;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = HostsDelight.MOD_ID)
public final class GuestEvents {
    @SubscribeEvent
    static void teachTableManners(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof PathfinderMob mob) {
            GuestType type = GuestType.of(mob);
            if (type != null) {
                mob.goalSelector.addGoal(0, new AttendDinnerGoal(mob, type));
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
        if (!(event.getEntity() instanceof PathfinderMob guest) || guest.level().isClientSide || !(event.getSource().getEntity() instanceof Player player)) {
            return;
        }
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
