package hostsdelight;

import hostsdelight.mixin.ParrotAccessor;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModCreativeTab;
import hostsdelight.registry.ModEntities;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.ComposterBlock;

/** The parts of setting up the mod that all loaders share. */
public final class HostsDelight {
    public static final String MOD_ID = "hostsdelight";

    /** Loads the classes that register things. Blocks come first, because the rest is made with them. */
    public static void register() {
        ModBlocks.register();
        ModItems.register();
        ModBlockEntities.register();
        ModEntities.register();
        ModCreativeTab.register();
        ModRecipes.register();
    }

    /** Changes to the game's own lists, which can only be made once everything is registered. */
    public static void setup() {
        ComposterBlock.COMPOSTABLES.put(ModItems.DUSKBELL_SEEDS.get(), 0.3F);
        ComposterBlock.COMPOSTABLES.put(ModItems.DUSKBELL.get(), 0.65F);
        ComposterBlock.COMPOSTABLES.put(ModItems.WILD_DUSKBELLS.get(), 0.65F);
        ParrotAccessor.hostsdelight$tameFood().add(ModItems.DUSKBELL_SEEDS.get());
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    private HostsDelight() {
    }
}
