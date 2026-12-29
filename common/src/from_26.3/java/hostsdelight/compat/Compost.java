package hostsdelight.compat;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Since Minecraft 26.3, what can go into a composter is a property of the item. */
public final class Compost {
    public static Item.Properties low(Item.Properties properties) {
        return properties.compostable(ContextIntProviders.COMPOSTABLE_LOW);
    }

    public static Item.Properties medium(Item.Properties properties) {
        return properties.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM);
    }

    private Compost() {
    }
}
