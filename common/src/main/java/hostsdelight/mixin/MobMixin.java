package hostsdelight.mixin;

import hostsdelight.guest.Dinners;
import hostsdelight.guest.GuestEvents;
import hostsdelight.guest.GuestState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class MobMixin {
    @Shadow
    @Final
    protected GoalSelector goalSelector;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void hostsdelight$teachTableManners(CallbackInfo callback) {
        Mob mob = (Mob) (Object) this;
        Goal manners = mob.level() == null || mob.level().isClientSide() ? null : GuestEvents.tableManners(mob);
        if (manners != null) {
            goalSelector.addGoal(0, manners);
        }
    }

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$keepTruce(@Nullable LivingEntity target, CallbackInfo callback) {
        Mob mob = (Mob) (Object) this;
        if (target != null && !mob.level().isClientSide() && Dinners.forbidsAttack(mob, target)) {
            callback.cancel();
        }
    }

    @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$keepGuestsAround(CallbackInfo callback) {
        Mob mob = (Mob) (Object) this;
        if (GuestState.of(mob).isActive()) {
            mob.setNoActionTime(0);
            callback.cancel();
        }
    }
}
