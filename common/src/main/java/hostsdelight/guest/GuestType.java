package hostsdelight.guest;

import hostsdelight.registry.ModTags;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The kinds of mob that accept dinner invitations. What each likes and hates is decided by item tags.
 * The Warden is not one of them: it does not share a table, so it has a {@link WardenFeast} of its own.
 */
public enum GuestType {
    ZOMBIE("Mortimer Gladys Barnaby Edith Rupert Agnes Cuthbert Mildred Norbert Prudence Ambrose Winifred",
            "zombie", "husk", "frostbite"),
    SKELETON("Ossian Tibia Humphrey Clavicle Marrow Femke Rattles Calder Sternum Ulna Yorick Patella",
            "skeleton", "stray", "bogged", "parched"),
    CREEPER("Fizz Fuse Sizzle Basil Ember Hiss Moss Crackle Pip Sprig Boomer Fern",
            "creeper"),
    SPIDER("Dewdrop Lacey Octavia Weaver Skitter Bobbin Thimble Silky Webster Charity Knit Tangle",
            "spider", "cave_spider"),
    ENDERMAN("Umber Longfellow Violet Void Slim Eclipse Pearl Hollow Wander Nightshade Dusk Lanky",
            "enderman"),
    WITCH("Hazel Bramble Endora Nettle Wortle Brunhilda Mugwort Sorrel Tansy Elderberry Morwenna Thistle",
            "witch"),
    PHANTOM("Drowsy Gale Zephyr Nimbus Swoop Lull Mistral Snooze Kite Moonbeam Drift Yawn",
            "phantom");

    private static final double CAT_SCARE_RANGE = 6.0;

    /** What regulars of this kind may turn out to be called. */
    private final List<String> names;
    private final Set<EntityType<?>> mobs;
    private final TagKey<Item> likes;
    private final TagKey<Item> hates;

    /** @param mobs their ids. Not every version of the game has all of them, and for one that it lacks it would answer with a pig. */
    GuestType(String names, String... mobs) {
        this.names = List.of(names.split(" "));
        this.mobs = Arrays.stream(mobs).map(Identifier::withDefaultNamespace).filter(BuiltInRegistries.ENTITY_TYPE::containsKey)
                .<EntityType<?>>map(BuiltInRegistries.ENTITY_TYPE::getValue).collect(Collectors.toUnmodifiableSet());
        this.likes = ModTags.item("guest_likes/" + id());
        this.hates = ModTags.item("guest_hates/" + id());
    }

    @Nullable
    public static GuestType of(Entity entity) {
        return of(entity.getType());
    }

    @Nullable
    public static GuestType of(EntityType<?> mob) {
        for (GuestType type : values()) {
            if (type.mobs.contains(mob)) {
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

    List<String> names() {
        return names;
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
