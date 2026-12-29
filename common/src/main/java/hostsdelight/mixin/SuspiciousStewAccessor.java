package hostsdelight.mixin;

import java.util.function.Consumer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SuspiciousStewItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SuspiciousStewItem.class)
public interface SuspiciousStewAccessor {
    @Invoker("listPotionEffects")
    static void hostsdelight$listEffects(ItemStack stew, Consumer<MobEffectInstance> effects) {
        throw new AssertionError();
    }
}
