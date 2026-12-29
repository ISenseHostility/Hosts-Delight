package hostsdelight.neoforge;

import hostsdelight.HostsDelight;
import hostsdelight.client.DishTooltip;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = HostsDelight.MOD_ID, dist = Dist.CLIENT)
public class HostsDelightNeoForgeClient {
    public HostsDelightNeoForgeClient(IEventBus modBus, ModContainer container) {
        NeoForgeRenderers.register(modBus);
        NeoForge.EVENT_BUS.addListener(HostsDelightNeoForgeClient::showTastes);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static void showTastes(ItemTooltipEvent event) {
        DishTooltip.showTastes(event.getItemStack(), event.getToolTip());
    }
}
