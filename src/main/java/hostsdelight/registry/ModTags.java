package hostsdelight.registry;

import hostsdelight.HostsDelight;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;

public final class ModTags {
    /** Extra items the supper table accepts, for dishes that are not edible items themselves. */
    public static final TagKey<Item> SERVABLE = item("servable");

    /** Dishes that count towards the feast a Warden expects. */
    public static final TagKey<Item> WARDEN_FEAST = item("warden_feast");
    /** Effects a witch may stir into a dish. */
    public static final TagKey<MobEffect> WITCH_SEASONINGS = TagKey.create(Registries.MOB_EFFECT, HostsDelight.id("witch_seasonings"));

    public static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, HostsDelight.id(path));
    }

    private ModTags() {
    }
}
