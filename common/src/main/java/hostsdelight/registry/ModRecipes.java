package hostsdelight.registry;

import hostsdelight.Platform;
import hostsdelight.item.SilkWrappingRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

public final class ModRecipes {
    public static final Supplier<RecipeSerializer<SilkWrappingRecipe>> SILK_WRAPPING = Platform.INSTANCE.register(BuiltInRegistries.RECIPE_SERIALIZER, "silk_wrapping",
            () -> new SimpleCraftingRecipeSerializer<>(SilkWrappingRecipe::new));

    public static void register() {
    }

    private ModRecipes() {
    }
}
