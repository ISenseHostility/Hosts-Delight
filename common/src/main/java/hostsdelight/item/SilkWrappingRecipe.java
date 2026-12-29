package hostsdelight.item;

import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModRecipes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** One silk wrap and up to eight of the same meal give those meals back, able to stack to 64. */
public class SilkWrappingRecipe extends CustomRecipe {
    public SilkWrappingRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return !wrap(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return wrap(input);
    }

    private static ItemStack wrap(CraftingContainer input) {
        ItemStack meal = ItemStack.EMPTY;
        int meals = 0;
        int wraps = 0;
        for (ItemStack stack : input.getItems()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModItems.SILK_WRAP.get())) {
                wraps++;
            } else if (meal.isEmpty() && canWrap(stack)) {
                meal = stack;
                meals++;
            } else if (!meal.isEmpty() && ItemStack.isSameItemSameTags(meal, stack)) {
                meals++;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (wraps != 1 || meals == 0) {
            return ItemStack.EMPTY;
        }
        ItemStack wrapped = meal.copyWithCount(meals);
        DishNotes.wrap(wrapped);
        DishNotes.addLore(wrapped, Component.translatable("item.hostsdelight.silk_wrapped.tooltip").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)));
        return wrapped;
    }

    private static boolean canWrap(ItemStack stack) {
        return stack.isEdible() && stack.getMaxStackSize() < DishNotes.WRAPPED_STACK_SIZE && !stack.isDamageableItem();
    }

    /** The bowls and bottles stay with the wrapped meals. Handing them back here as well would make them out of nothing. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        return NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SILK_WRAPPING.get();
    }
}
