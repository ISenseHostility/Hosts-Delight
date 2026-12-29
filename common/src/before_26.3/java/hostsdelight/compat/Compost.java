package hostsdelight.compat;

import net.minecraft.world.item.Item;

/** Before Minecraft 26.3, what can go into a composter is up to the mod loader. */
public final class Compost {
    public static Item.Properties low(Item.Properties properties) {
        return properties;
    }

    public static Item.Properties medium(Item.Properties properties) {
        return properties;
    }

    private Compost() {
    }
}
