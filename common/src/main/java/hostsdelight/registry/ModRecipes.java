package hostsdelight.registry;

import com.mojang.serialization.MapCodec;
import hostsdelight.Platform;
import hostsdelight.item.SilkWrappingRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ModRecipes {
    public static final Supplier<RecipeSerializer<SilkWrappingRecipe>> SILK_WRAPPING = Platform.INSTANCE.register(BuiltInRegistries.RECIPE_SERIALIZER, "silk_wrapping",
            () -> new RecipeSerializer<>(MapCodec.unit(SilkWrappingRecipe.INSTANCE), StreamCodec.unit(SilkWrappingRecipe.INSTANCE)));

    public static void register() {
    }

    private ModRecipes() {
    }
}
