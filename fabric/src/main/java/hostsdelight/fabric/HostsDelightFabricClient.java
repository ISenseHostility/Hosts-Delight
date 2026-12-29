package hostsdelight.fabric;

import hostsdelight.client.DishTooltip;
import hostsdelight.client.GuestbookScreen;
import hostsdelight.network.OpenGuestbookPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class HostsDelightFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricRenderers.register();
        ItemTooltipCallback.EVENT.register((stack, context, flag, tooltip) -> DishTooltip.showTastes(stack, tooltip));
        ClientPlayNetworking.registerGlobalReceiver(OpenGuestbookPayload.TYPE, (payload, context) -> GuestbookScreen.open(payload));
    }
}
