package hostsdelight.forge;

import hostsdelight.client.DishTooltip;
import hostsdelight.client.GuestbookScreen;
import hostsdelight.client.SupperTableRenderer;
import hostsdelight.network.OpenGuestbookPayload;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkEvent;

final class HostsDelightForgeClient {
    static void init(IEventBus modBus) {
        modBus.addListener(HostsDelightForgeClient::registerRenderers);
        MinecraftForge.EVENT_BUS.addListener(HostsDelightForgeClient::showTastes);
        HostsDelightForge.GUESTBOOK.addListener(HostsDelightForgeClient::openGuestbook);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
    }

    private static void showTastes(ItemTooltipEvent event) {
        DishTooltip.showTastes(event.getItemStack(), event.getToolTip());
    }

    private static void openGuestbook(NetworkEvent.ServerCustomPayloadEvent event) {
        OpenGuestbookPayload payload = OpenGuestbookPayload.read(event.getPayload());
        NetworkEvent.Context context = event.getSource().get();
        context.enqueueWork(() -> GuestbookScreen.open(payload));
        context.setPacketHandled(true);
    }

    private HostsDelightForgeClient() {
    }
}
