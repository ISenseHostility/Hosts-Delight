package hostsdelight.registry;

import hostsdelight.HostsDelight;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    /** Extra items the supper table accepts, for dishes that are not edible items themselves. */
    public static final TagKey<Item> SERVABLE = item("servable");

    public static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, HostsDelight.id(path));
    }

    private ModTags() {
    }
}
