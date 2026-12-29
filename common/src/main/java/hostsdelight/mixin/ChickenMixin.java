package hostsdelight.mixin;

import hostsdelight.registry.ModItems;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Newer versions have a tag for what chickens eat. */
@Mixin(Chicken.class)
public class ChickenMixin {
    @Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
    private void hostsdelight$eatSeeds(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (stack.is(ModItems.DUSKBELL_SEEDS.get())) {
            callback.setReturnValue(true);
        }
    }

    @ModifyArg(method = "registerGoals", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/TemptGoal;<init>(Lnet/minecraft/world/entity/PathfinderMob;DLnet/minecraft/world/item/crafting/Ingredient;Z)V"))
    private Ingredient hostsdelight$followSeeds(Ingredient food) {
        return Ingredient.of(Stream.concat(Arrays.stream(food.getItems()), Stream.of(new ItemStack(ModItems.DUSKBELL_SEEDS.get()))));
    }
}
