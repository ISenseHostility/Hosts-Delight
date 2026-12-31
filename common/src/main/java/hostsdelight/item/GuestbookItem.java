package hostsdelight.item;

import hostsdelight.HostsConfig;
import hostsdelight.guest.Guestbooks;
import hostsdelight.guest.Milestones;
import hostsdelight.network.OpenGuestbookPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Shows whoever opens it their own guests. The notes themselves are kept with the world, so losing the book loses nothing. */
public class GuestbookItem extends Item {
    public GuestbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader) {
            Milestones.check(reader);
            OpenGuestbookPayload payload = new OpenGuestbookPayload(Guestbooks.of(reader.server).read(reader.getUUID()), HostsConfig.VISITS_TO_BECOME_REGULAR.get());
            reader.connection.send(new ClientboundCustomPayloadPacket(payload));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.hostsdelight.guestbook.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
