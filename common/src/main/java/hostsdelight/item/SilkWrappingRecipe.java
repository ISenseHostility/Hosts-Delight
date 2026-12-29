package hostsdelight.item;

import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** One silk wrap and up to eight of the same meal give those meals back, able to stack to 64. */
public class SilkWrappingRecipe extends CustomRecipe {
    private static final int WRAPPED_STACK_SIZE = 64;

    public SilkWrappingRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !wrap(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return wrap(input);
    }

    private static ItemStack wrap(CraftingInput input) {
        ItemStack meal = ItemStack.EMPTY;
        int meals = 0;
        int wraps = 0;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModItems.SILK_WRAP.get())) {
                wraps++;
            } else if (meal.isEmpty() && canWrap(stack)) {
                meal = stack;
                meals++;
            } else if (!meal.isEmpty() && ItemStack.isSameItemSameComponents(meal, stack)) {
                meals++;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (wraps != 1 || meals == 0) {
            return ItemStack.EMPTY;
        }
        ItemStack wrapped = meal.copyWithCount(meals);
        wrapped.set(DataComponents.MAX_STACK_SIZE, WRAPPED_STACK_SIZE);
        List<Component> lore = new ArrayList<>(wrapped.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        lore.add(Component.translatable("item.hostsdelight.silk_wrapped.tooltip").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)));
        wrapped.set(DataComponents.LORE, new ItemLore(lore));
        return wrapped;
    }

    private static boolean canWrap(ItemStack stack) {
        return stack.has(DataComponents.FOOD) && stack.getMaxStackSize() < WRAPPED_STACK_SIZE && !stack.isDamageableItem();
    }

    /** The bowls and bottles stay with the wrapped meals. Handing them back here as well would make them out of nothing. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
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
