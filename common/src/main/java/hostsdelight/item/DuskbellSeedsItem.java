package hostsdelight.item;

import hostsdelight.registry.ModBlocks;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public class DuskbellSeedsItem extends BlockItem {
    public DuskbellSeedsItem(Properties properties) {
        super(ModBlocks.DUSKBELLS.get(), properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.hostsdelight.duskbell_seeds.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
