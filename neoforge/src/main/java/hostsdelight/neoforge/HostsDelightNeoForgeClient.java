package hostsdelight.neoforge;

import hostsdelight.HostsDelight;
import hostsdelight.client.DishTooltip;
import hostsdelight.client.SupperTableRenderer;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = HostsDelight.MOD_ID, dist = Dist.CLIENT)
public class HostsDelightNeoForgeClient {
    public HostsDelightNeoForgeClient(IEventBus modBus, ModContainer container) {
        modBus.addListener(HostsDelightNeoForgeClient::registerRenderers);
        NeoForge.EVENT_BUS.addListener(HostsDelightNeoForgeClient::showTastes);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
    }

    private static void showTastes(ItemTooltipEvent event) {
        DishTooltip.showTastes(event.getItemStack(), event.getToolTip());
    }
}
