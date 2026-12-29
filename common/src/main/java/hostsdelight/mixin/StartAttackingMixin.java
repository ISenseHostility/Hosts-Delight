package hostsdelight.mixin;

import hostsdelight.guest.Dinners;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StartAttacking.class)
public class StartAttackingMixin {
    /** Mobs with a brain, such as piglins, keep their target in it. They never call {@link Mob#setTarget}. */
    @ModifyVariable(method = "create(Lnet/minecraft/world/entity/ai/behavior/StartAttacking$StartAttackingCondition;Lnet/minecraft/world/entity/ai/behavior/StartAttacking$TargetFinder;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
            at = @At("HEAD"), argsOnly = true)
    private static StartAttacking.TargetFinder<Mob> hostsdelight$keepTruce(StartAttacking.TargetFinder<Mob> findTarget) {
        return (level, mob) -> findTarget.get(level, mob).filter(target -> !Dinners.forbidsAttack(mob, target));
    }
}
