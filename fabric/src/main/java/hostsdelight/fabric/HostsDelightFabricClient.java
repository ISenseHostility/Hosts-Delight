package hostsdelight.fabric;

import hostsdelight.client.DishTooltip;
import hostsdelight.client.GuestbookScreen;
import hostsdelight.client.SupperTableRenderer;
import hostsdelight.network.OpenGuestbookPayload;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;

public class HostsDelightFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.SEAT.get(), NoopRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
        // Fabric does not read the render type from the models.
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), ModBlocks.DUSKBELLS.get(), ModBlocks.WILD_DUSKBELLS.get());
        ItemTooltipCallback.EVENT.register((stack, flag, tooltip) -> DishTooltip.showTastes(stack, tooltip));
        ClientPlayNetworking.registerGlobalReceiver(OpenGuestbookPayload.ID, (client, handler, buffer, sender) -> {
            OpenGuestbookPayload payload = OpenGuestbookPayload.read(buffer);
            client.execute(() -> GuestbookScreen.open(payload));
        });
    }
}
