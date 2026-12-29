package hostsdelight.mixin;

import hostsdelight.guest.GuestEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    /** At the end, so that hits which are blocked or otherwise come to nothing still count, but not those the game refuses. */
    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void hostsdelight$breakTruce(ServerLevel level, DamageSource source, float amount, CallbackInfo callback) {
        if ((Object) this instanceof Mob guest && !guest.level().isClientSide() && source.getEntity() instanceof Player player) {
            GuestEvents.breakTruce(guest, player);
        }
    }

    /** Only once it is certain, as other mods can call off a death. */
    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"))
    private void hostsdelight$buryGuest(DamageSource cause, CallbackInfo callback) {
        if ((Object) this instanceof Mob guest && !guest.level().isClientSide()) {
            GuestEvents.buryGuest(guest, cause);
        }
    }
}
