package hostsdelight.neoforge.mixin;

import hostsdelight.Platform;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vectorwing.farmersdelight.common.crafting.CookingPotRecipe;

/**
 * The port of Farmer's Delight for 26.1.2 crashes once a Cooking Pot is done with a recipe that does not say what the dish is served in,
 * and hardly any recipe does. The ones for later versions take what the dish itself leaves behind, so this does the same.
 */
@Mixin(CookingPotRecipe.class)
public class CookingPotRecipeMixin {
    @Inject(method = "getOutputContainer", at = @At("HEAD"), cancellable = true, require = 0)
    private void hostsdelight$askTheDish(CallbackInfoReturnable<ItemStack> result) {
        CookingPotRecipe recipe = (CookingPotRecipe) (Object) this;
        if (recipe.getContainerOverride().isEmpty()) {
            result.setReturnValue(Platform.INSTANCE.craftingRemainder(recipe.assemble(null)));
        }
    }
}
