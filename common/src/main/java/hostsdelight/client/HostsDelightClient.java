package hostsdelight.client;

import hostsdelight.HostsDelight;
import hostsdelight.guest.GuestType;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.network.chat.Component;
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
public class HostsDelightClient {
    public HostsDelightClient(IEventBus modBus, ModContainer container) {
        modBus.addListener(HostsDelightClient::registerRenderers);
        NeoForge.EVENT_BUS.addListener(HostsDelightClient::showTastes);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
    }

    /** Dishes say who would come for them, and who would take them as an insult. */
    private static void showTastes(ItemTooltipEvent event) {
        boolean everyone = Arrays.stream(GuestType.values()).allMatch(type -> type.likes(event.getItemStack()));
        if (everyone) {
            event.getToolTip().add(Component.translatable("hostsdelight.taste.everyone").withStyle(ChatFormatting.DARK_GREEN));
        }
        for (GuestType type : GuestType.values()) {
            if (!everyone && type.likes(event.getItemStack())) {
                event.getToolTip().add(Component.translatable("hostsdelight.taste.likes", type.plural()).withStyle(ChatFormatting.DARK_GREEN));
            }
            if (type.hates(event.getItemStack())) {
                event.getToolTip().add(Component.translatable("hostsdelight.taste.hates", type.plural()).withStyle(ChatFormatting.RED));
            }
        }
    }
}
