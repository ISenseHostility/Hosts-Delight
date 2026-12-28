package hostsdelight.guest;

import hostsdelight.registry.ModTags;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The kinds of mob that accept dinner invitations. What each likes and hates is decided by item tags. */
public enum GuestType {
    ZOMBIE(EntityType.ZOMBIE, EntityType.HUSK),
    SKELETON(EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED),
    CREEPER(EntityType.CREEPER);

    private final Set<EntityType<?>> mobs;
    private final TagKey<Item> likes;
    private final TagKey<Item> hates;

    GuestType(EntityType<?>... mobs) {
        this.mobs = Set.of(mobs);
        this.likes = ModTags.item("guest_likes/" + id());
        this.hates = ModTags.item("guest_hates/" + id());
    }

    @Nullable
    public static GuestType of(Entity entity) {
        for (GuestType type : values()) {
            if (type.mobs.contains(entity.getType())) {
                return type;
            }
        }
        return null;
    }

    public static boolean anyoneLikes(ItemStack dish) {
        for (GuestType type : values()) {
            if (type.likes(dish)) {
                return true;
            }
        }
        return false;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean likes(ItemStack dish) {
        return dish.is(likes);
    }

    public boolean hates(ItemStack dish) {
        return dish.is(hates);
    }

    public Component plural() {
        return Component.translatable("hostsdelight.guest." + id());
    }
}
