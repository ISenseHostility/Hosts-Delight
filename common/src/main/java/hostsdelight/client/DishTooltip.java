package hostsdelight.client;

import hostsdelight.guest.GuestType;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class DishTooltip {
    /** Dishes say who would come for them, and who would take them as an insult. */
    public static void showTastes(ItemStack dish, List<Component> tooltip) {
        boolean everyone = Arrays.stream(GuestType.values()).allMatch(type -> type.likes(dish));
        if (everyone) {
            tooltip.add(Component.translatable("hostsdelight.taste.everyone").withStyle(ChatFormatting.DARK_GREEN));
        }
        for (GuestType type : GuestType.values()) {
            if (!everyone && type.likes(dish)) {
                tooltip.add(Component.translatable("hostsdelight.taste.likes", type.plural()).withStyle(ChatFormatting.DARK_GREEN));
            }
            if (type.hates(dish)) {
                tooltip.add(Component.translatable("hostsdelight.taste.hates", type.plural()).withStyle(ChatFormatting.RED));
            }
        }
    }

    private DishTooltip() {
    }
}
