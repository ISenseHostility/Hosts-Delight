package hostsdelight.fabric;

import hostsdelight.registry.ModItems;
import net.fabricmc.fabric.api.registry.CompostableRegistry;

final class FabricCompost {
    static void register() {
        CompostableRegistry.INSTANCE.add(ModItems.DUSKBELL_SEEDS.get(), 0.3F);
        CompostableRegistry.INSTANCE.add(ModItems.DUSKBELL.get(), 0.65F);
        CompostableRegistry.INSTANCE.add(ModItems.WILD_DUSKBELLS.get(), 0.65F);
    }

    private FabricCompost() {
    }
}
