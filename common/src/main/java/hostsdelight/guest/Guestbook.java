package hostsdelight.guest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** One host's memory of their dinners: what each kind of guest made of the food, and everyone who might come again. */
public final class Guestbook {
    /** The Warden is no {@link GuestType}, but it does get a page. */
    public static final String WARDEN = "warden";
    /** How many guests who are not regulars yet are remembered. The one not seen for longest is forgotten first. */
    static final int MOST_STRANGERS = 24;

    public static final Codec<Guestbook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Page.CODEC).fieldOf("pages").forGetter(book -> book.pages),
            KnownGuest.CODEC.listOf().fieldOf("guests").forGetter(book -> List.copyOf(book.guests.values()))
    ).apply(instance, Guestbook::new));

    private final Map<String, Page> pages;
    private final Map<UUID, KnownGuest> guests = new LinkedHashMap<>();

    public Guestbook() {
        this(Map.of(), List.of());
    }

    private Guestbook(Map<String, Page> pages, List<KnownGuest> guests) {
        this.pages = new LinkedHashMap<>(pages);
        guests.forEach(guest -> this.guests.put(guest.id(), guest));
    }

    public Page page(String kind) {
        return pages.getOrDefault(kind, Page.EMPTY);
    }

    @Nullable
    public KnownGuest get(UUID id) {
        return guests.get(id);
    }

    public Collection<KnownGuest> guests() {
        return Collections.unmodifiableCollection(guests.values());
    }

    // ---- Writing in it ----

    void addDish(String kind, Identifier dish) {
        pages.put(kind, page(kind).enjoying(dish));
    }

    void addVisit(String kind) {
        pages.put(kind, page(kind).visited());
    }

    void addInsult(String kind, Identifier dish) {
        pages.put(kind, page(kind).insultedBy(dish));
    }

    /** Notes down a meal. Returns the guest as it is now known, which may be as a regular for the first time. */
    public KnownGuest addMeal(Mob mob, Identifier dish, long night, int visitsToBecomeRegular) {
        GuestType kind = GuestType.of(mob);
        KnownGuest before = guests.get(mob.getUUID());
        KnownGuest guest = (before == null ? KnownGuest.meet(mob) : before).afterMeal(dish, night, mob.level().dimension());
        if (guest.wasTagged(mob)) {
            guest = guest.settled(true);
            if (guest.isRegular()) {
                guest = guest.as(new KnownGuest.Identity(mob.getCustomName().getString(), guest.regular().get().napkin()));
            }
        }
        if (kind != null) {
            addDish(kind.id(), dish);
            if (before == null || guest.visits() > before.visits()) {
                addVisit(kind.id());
            }
            if (!guest.isRegular() && guest.visits() >= visitsToBecomeRegular) {
                String name = mob.hasCustomName() ? mob.getCustomName().getString() : pickName(kind, mob.getRandom());
                guest = guest.as(new KnownGuest.Identity(name, pickNapkin(mob.getRandom())));
            }
        }
        guests.put(guest.id(), guest);
        forgetStrangers();
        return guest;
    }

    @Nullable
    KnownGuest strikeOff(UUID id) {
        return guests.remove(id);
    }

    /** Whatever kept this guest in the world, it is gone now, so it can be called back from anywhere again. */
    boolean unsettle(UUID id) {
        KnownGuest guest = guests.get(id);
        if (guest == null || !guest.settled()) {
            return false;
        }
        guests.put(id, guest.settled(false));
        return true;
    }

    /** This book with an earlier one of the same host in front of it. */
    Guestbook continuing(Guestbook earlier) {
        Guestbook both = new Guestbook(earlier.pages, List.copyOf(earlier.guests.values()));
        pages.forEach((kind, page) -> both.pages.merge(kind, page, Page::and));
        guests.forEach((id, guest) -> both.guests.merge(id, guest, KnownGuest::and));
        both.forgetStrangers();
        return both;
    }

    private void forgetStrangers() {
        List<KnownGuest> strangers = guests.values().stream().filter(guest -> !guest.isRegular()).sorted(Comparator.comparingLong(KnownGuest::lastNight)).toList();
        for (int i = 0; i < strangers.size() - MOST_STRANGERS; i++) {
            guests.remove(strangers.get(i).id());
        }
    }

    private String pickName(GuestType kind, RandomSource random) {
        Set<String> taken = guests.values().stream().flatMap(guest -> guest.regular().stream()).map(KnownGuest.Identity::name).collect(Collectors.toSet());
        List<String> names = kind.names();
        List<String> free = names.stream().filter(name -> !taken.contains(name)).toList();
        if (!free.isEmpty()) {
            return free.get(random.nextInt(free.size()));
        }
        String name = names.get(random.nextInt(names.size()));
        int number = 2;
        while (taken.contains(name + " " + number)) {
            number++;
        }
        return name + " " + number;
    }

    private DyeColor pickNapkin(RandomSource random) {
        Set<DyeColor> free = EnumSet.allOf(DyeColor.class);
        guests.values().stream().flatMap(guest -> guest.regular().stream()).map(KnownGuest.Identity::napkin).forEach(free::remove);
        List<DyeColor> choices = List.copyOf(free.isEmpty() ? EnumSet.allOf(DyeColor.class) : free);
        return choices.get(random.nextInt(choices.size()));
    }

    // ---- Calling guests back ----

    /**
     * Everyone from this dimension who has not eaten yet tonight: regulars first, then those closest to becoming one.
     * Those with a name tag are still around somewhere, and come on their own if they can hear the bell.
     */
    List<KnownGuest> expected(ResourceKey<Level> dimension, long night) {
        return guests.values().stream()
                .filter(guest -> guest.home() == dimension && !guest.settled() && guest.lastNight() != night)
                .sorted(Comparator.comparing(KnownGuest::isRegular).reversed()
                        .thenComparing(Comparator.comparingInt(KnownGuest::visits).reversed()))
                .toList();
    }

    /** What the host has learnt about one kind of guest. Dishes are kept by id, so that removing a food mod does no harm. */
    public record Page(int visits, List<Identifier> enjoyed, List<Identifier> insults) {
        static final Page EMPTY = new Page(0, List.of(), List.of());

        static final Codec<Page> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("visits").forGetter(Page::visits),
                Identifier.CODEC.listOf().fieldOf("enjoyed").forGetter(Page::enjoyed),
                Identifier.CODEC.listOf().fieldOf("insults").forGetter(Page::insults)
        ).apply(instance, Page::new));

        Page visited() {
            return new Page(visits + 1, enjoyed, insults);
        }

        Page enjoying(Identifier dish) {
            return new Page(visits, with(enjoyed, dish), insults);
        }

        Page insultedBy(Identifier dish) {
            return new Page(visits, enjoyed, with(insults, dish));
        }

        Page and(Page later) {
            Page both = new Page(visits + later.visits, enjoyed, insults);
            for (Identifier dish : later.enjoyed) {
                both = both.enjoying(dish);
            }
            for (Identifier dish : later.insults) {
                both = both.insultedBy(dish);
            }
            return both;
        }

        private static List<Identifier> with(List<Identifier> dishes, Identifier dish) {
            if (dishes.contains(dish)) {
                return dishes;
            }
            List<Identifier> more = new ArrayList<>(dishes);
            more.add(dish);
            return List.copyOf(more);
        }
    }
}
