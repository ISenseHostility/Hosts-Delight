package hostsdelight.guest;

import hostsdelight.registry.ModTags;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * The kinds of mob that accept dinner invitations. What each likes and hates is decided by item tags.
 * The Warden is not one of them: it does not share a table, so it has a {@link WardenFeast} of its own.
 */
public enum GuestType {
    ZOMBIE(EntityType.ZOMBIE, EntityType.HUSK),
    SKELETON(EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED),
    CREEPER(EntityType.CREEPER),
    SPIDER(EntityType.SPIDER, EntityType.CAVE_SPIDER),
    ENDERMAN(EntityType.ENDERMAN),
    WITCH(EntityType.WITCH),
    PHANTOM(EntityType.PHANTOM);

    private static final double CAT_SCARE_RANGE = 6.0;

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

    /** Whether this kind of guest would sit down there at all, whatever is on the plate. */
    public boolean wouldSitAt(ServerLevel level, BlockPos chair) {
        return switch (this) {
            case CREEPER -> !catNear(level, chair);
            case PHANTOM -> !catNear(level, chair) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, chair.getX(), chair.getZ()) <= chair.getY() + 2;
            case ENDERMAN -> !level.isRainingAt(chair.above());
            default -> true;
        };
    }

    private static boolean catNear(ServerLevel level, BlockPos chair) {
        AABB area = new AABB(chair).inflate(CAT_SCARE_RANGE);
        return !level.getEntitiesOfClass(Cat.class, area).isEmpty() || !level.getEntitiesOfClass(Ocelot.class, area).isEmpty();
    }

    public Component plural() {
        return Component.translatable("hostsdelight.guest." + id());
    }
}
