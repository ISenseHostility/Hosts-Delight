package hostsdelight;

import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModComponents;
import hostsdelight.registry.ModCreativeTab;
import hostsdelight.registry.ModEntities;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModRecipes;
import net.minecraft.resources.ResourceLocation;

/** The parts of setting up the mod that all loaders share. */
public final class HostsDelight {
    public static final String MOD_ID = "hostsdelight";

    /** Loads the classes that register things. Blocks come first, because the rest is made with them. */
    public static void register() {
        ModComponents.register();
        ModBlocks.register();
        ModItems.register();
        ModBlockEntities.register();
        ModEntities.register();
        ModAttachments.register();
        ModCreativeTab.register();
        ModRecipes.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private HostsDelight() {
    }
}
