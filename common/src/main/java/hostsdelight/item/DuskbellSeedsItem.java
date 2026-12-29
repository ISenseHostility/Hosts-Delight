package hostsdelight.item;

import hostsdelight.registry.ModBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class DuskbellSeedsItem extends ItemNameBlockItem {
    public DuskbellSeedsItem(Properties properties) {
        super(ModBlocks.DUSKBELLS.get(), properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.hostsdelight.duskbell_seeds.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
