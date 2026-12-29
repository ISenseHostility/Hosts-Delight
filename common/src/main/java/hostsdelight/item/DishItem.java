package hostsdelight.item;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/** Food that says what it does to you. Farmer's Delight has a class for that too, but it hands back bowls in another way on each mod loader. */
public class DishItem extends Item {
    public DishItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return;
        }
        consumable.onConsumeEffects().forEach(effect -> {
            if (effect instanceof ApplyStatusEffectsConsumeEffect applied) {
                PotionContents.addPotionTooltip(applied.effects(), tooltip, 1.0F, context.tickRate());
            }
        });
    }
}
