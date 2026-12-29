package hostsdelight.mixin;

import hostsdelight.guest.Dinners;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StartAttacking.class)
public class StartAttackingMixin {
    /** Mobs with a brain, such as piglins, keep their target in it. They never call {@link Mob#setTarget}. */
    @ModifyVariable(method = "create(Ljava/util/function/Predicate;Ljava/util/function/Function;)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;",
            at = @At("HEAD"), argsOnly = true)
    private static Function<Mob, Optional<? extends LivingEntity>> hostsdelight$keepTruce(Function<Mob, Optional<? extends LivingEntity>> findTarget) {
        return mob -> findTarget.apply(mob).filter(target -> !Dinners.forbidsAttack(mob, target));
    }
}
