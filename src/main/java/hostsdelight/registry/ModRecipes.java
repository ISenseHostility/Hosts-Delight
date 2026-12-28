package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.item.SilkWrappingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, HostsDelight.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SilkWrappingRecipe>> SILK_WRAPPING = SERIALIZERS.register("silk_wrapping",
            () -> new SimpleCraftingRecipeSerializer<>(SilkWrappingRecipe::new));

    private ModRecipes() {
    }
}
