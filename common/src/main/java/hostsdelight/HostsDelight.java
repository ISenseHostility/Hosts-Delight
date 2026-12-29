package hostsdelight;

import hostsdelight.guest.Souvenirs;
import hostsdelight.network.OpenGuestbookPayload;
import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModComponents;
import hostsdelight.registry.ModCreativeTab;
import hostsdelight.registry.ModEntities;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(HostsDelight.MOD_ID)
public class HostsDelight {
    public static final String MOD_ID = "hostsdelight";

    public HostsDelight(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModAttachments.ATTACHMENTS.register(modBus);
        ModCreativeTab.TABS.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        modBus.addListener(Souvenirs::registerDataMap);
        modBus.addListener(OpenGuestbookPayload::register);
        container.registerConfig(ModConfig.Type.COMMON, HostsConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
