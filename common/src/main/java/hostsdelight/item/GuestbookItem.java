package hostsdelight.item;

import hostsdelight.HostsConfig;
import hostsdelight.guest.Guestbooks;
import hostsdelight.guest.Milestones;
import hostsdelight.network.OpenGuestbookPayload;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Shows whoever opens it their own guests. The notes themselves are kept with the world, so losing the book loses nothing. */
public class GuestbookItem extends Item {
    public GuestbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader) {
            Milestones.check(reader);
            OpenGuestbookPayload payload = new OpenGuestbookPayload(Guestbooks.of(reader.level().getServer()).read(reader.getUUID()), HostsConfig.VISITS_TO_BECOME_REGULAR.get());
            reader.connection.send(new ClientboundCustomPayloadPacket(payload));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.hostsdelight.guestbook.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
