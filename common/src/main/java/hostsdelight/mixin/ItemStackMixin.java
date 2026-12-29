package hostsdelight.mixin;

import hostsdelight.item.DishNotes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets meals that are wrapped in silk stack. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "getMaxStackSize", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$stackWrappedMeals(CallbackInfoReturnable<Integer> callback) {
        if (DishNotes.isWrapped((ItemStack) (Object) this)) {
            callback.setReturnValue(DishNotes.WRAPPED_STACK_SIZE);
        }
    }

    /** Stews do not expect to come in stacks: eating one would leave a single bowl in place of them all. */
    @Inject(method = "finishUsingItem", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$eatOneAtATime(Level level, LivingEntity eater, CallbackInfoReturnable<ItemStack> callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (stack.getCount() == 1 || !DishNotes.isWrapped(stack)) {
            return;
        }
        ItemStack one = stack.copyWithCount(1);
        ItemStack left = one.finishUsingItem(level, eater);
        if (left != one || left.isEmpty()) {
            stack.shrink(1);
            if (!level.isClientSide && eater instanceof Player player && !left.isEmpty() && !player.getInventory().add(left)) {
                player.drop(left, false);
            }
        }
        callback.setReturnValue(stack);
    }
}
