package hostsdelight.guest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

/**
 * Someone who has eaten at a host's table before. The mob itself may well have burnt up or despawned since:
 * this is all it takes to have the same one walk in again on another night.
 *
 * @param looks     what sets this one apart from others of its kind, such as being a baby or charged
 * @param visits    the number of different nights it came to dinner
 * @param lastNight the last of those nights
 * @param settled   whether a name tag keeps it in the world, where it lives on between dinners
 * @param dishes    how often it ate what
 * @param regular   its name and napkin, once it has come often enough
 */
public record KnownGuest(UUID id, EntityType<?> type, ResourceKey<Level> home, CompoundTag looks, int visits, long lastNight, boolean settled,
                         Map<Identifier, Integer> dishes, Optional<Identity> regular) {
    private static final String[] LOOKS = {"IsBaby", "powered", "size"};

    public static final Codec<KnownGuest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(KnownGuest::id),
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("type").forGetter(KnownGuest::type),
            ResourceKey.codec(Registries.DIMENSION).fieldOf("home").forGetter(KnownGuest::home),
            CompoundTag.CODEC.xmap(KnownGuest::updateLooks, looks -> looks).fieldOf("looks").forGetter(KnownGuest::looks),
            Codec.INT.fieldOf("visits").forGetter(KnownGuest::visits),
            Codec.LONG.fieldOf("last_night").forGetter(KnownGuest::lastNight),
            Codec.BOOL.fieldOf("settled").forGetter(KnownGuest::settled),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).fieldOf("dishes").forGetter(KnownGuest::dishes),
            Identity.CODEC.optionalFieldOf("regular").forGetter(KnownGuest::regular)
    ).apply(instance, KnownGuest::new));

    static KnownGuest meet(Mob mob) {
        CompoundTag everything = Homecoming.save(mob);
        CompoundTag looks = new CompoundTag();
        for (String key : LOOKS) {
            if (everything.contains(key)) {
                looks.put(key, everything.get(key).copy());
            }
        }
        return new KnownGuest(mob.getUUID(), mob.getType(), mob.level().dimension(), looks, 0, -1L, false, Map.of(), Optional.empty());
    }

    /** Before Minecraft 1.21.5, phantoms wrote their size with a capital. */
    private static CompoundTag updateLooks(CompoundTag looks) {
        Tag size = looks.get("Size");
        if (size == null) {
            return looks;
        }
        CompoundTag updated = looks.copy();
        updated.remove("Size");
        updated.put("size", size);
        return updated;
    }

    /** The same guest, with what it did later on added to it. */
    KnownGuest and(KnownGuest later) {
        Map<Identifier, Integer> eaten = new HashMap<>(dishes);
        later.dishes.forEach((dish, times) -> eaten.merge(dish, times, Integer::sum));
        return new KnownGuest(id, type, later.home, looks, visits + later.visits, later.lastNight, later.settled, Map.copyOf(eaten), regular.or(() -> later.regular));
    }

    /** Several meals in one night still make one visit. */
    KnownGuest afterMeal(Identifier dish, long night, ResourceKey<Level> where) {
        Map<Identifier, Integer> eaten = new HashMap<>(dishes);
        eaten.merge(dish, 1, Integer::sum);
        return new KnownGuest(id, type, where, looks, night == lastNight ? visits : visits + 1, night, settled, Map.copyOf(eaten), regular);
    }

    KnownGuest as(Identity identity) {
        return new KnownGuest(id, type, home, looks, visits, lastNight, settled, dishes, Optional.of(identity));
    }

    KnownGuest settled(boolean nowSettled) {
        return new KnownGuest(id, type, home, looks, visits, lastNight, nowSettled, dishes, regular);
    }

    /** Whether someone gave this mob a name tag, rather than it having the name it goes by here. */
    boolean wasTagged(Mob mob) {
        return mob.isPersistenceRequired() && mob.hasCustomName()
                && regular.map(identity -> !identity.name().equals(mob.getCustomName().getString())).orElse(true);
    }

    public boolean isRegular() {
        return regular.isPresent();
    }

    public Component displayName() {
        return regular.<Component>map(identity -> Component.literal(identity.name())).orElse(type.getDescription());
    }

    public Optional<Identifier> favouriteDish() {
        return dishes.entrySet().stream()
                .max(Map.Entry.<Identifier, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey);
    }

    public record Identity(String name, DyeColor napkin) {
        static final Codec<Identity> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Identity::name),
                DyeColor.CODEC.fieldOf("napkin").forGetter(Identity::napkin)
        ).apply(instance, Identity::new));

        void applyTo(Mob mob) {
            mob.setCustomName(Component.literal(name));
            mob.setCustomNameVisible(true);
        }
    }
}
