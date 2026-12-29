package hostsdelight.mixin;

import hostsdelight.guest.Dinners;
import hostsdelight.guest.WardenFeastGoal;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Warden.class)
public class WardenMixin {
    /** While a Warden is at the table, {@link WardenFeastGoal} does its thinking. */
    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$mindTableManners(CallbackInfo callback) {
        if (WardenFeastGoal.isInCharge((Warden) (Object) this)) {
            callback.cancel();
        }
    }

    /** Wardens choose their targets without asking the game's events, so they have to be told about the truce here. */
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$respectTruce(@Nullable Entity target, CallbackInfoReturnable<Boolean> callback) {
        Warden warden = (Warden) (Object) this;
        if (!warden.level().isClientSide() && target instanceof LivingEntity living && Dinners.forbidsAttack(warden, living)) {
            callback.setReturnValue(false);
        }
    }
}
