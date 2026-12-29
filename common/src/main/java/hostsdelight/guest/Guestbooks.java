package hostsdelight.guest;

import com.mojang.serialization.Codec;
import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Every host's {@link Guestbook}, saved with the world. */
public final class Guestbooks extends SavedData {
    public static final Codec<Guestbooks> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Guestbook.CODEC).fieldOf("books").codec().xmap(Guestbooks::new, saved -> saved.books);
    private static final SavedDataType<Guestbooks> TYPE = new SavedDataType<>(HostsDelight.id("guestbooks"), () -> new Guestbooks(Map.of()), CODEC, null);

    private final Map<UUID, Guestbook> books = new HashMap<>();

    private Guestbooks(Map<UUID, Guestbook> books) {
        this.books.putAll(books);
    }

    public static Guestbooks of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The guestbook of a host, to read. It is empty if they never had anyone over. */
    public Guestbook read(UUID host) {
        return books.getOrDefault(host, new Guestbook());
    }

    public void write(UUID host, Consumer<Guestbook> entry) {
        entry.accept(books.computeIfAbsent(host, id -> new Guestbook()));
        setDirty();
    }

    // ---- Regulars ----

    /** Whether this mob is a regular at anyone's table. */
    static boolean isRegular(Mob mob) {
        return of(mob.level().getServer()).books.keySet().stream().anyMatch(host -> isRegularOf(mob, host));
    }

    public static boolean isRegularOf(Entity mob, UUID host) {
        MinecraftServer server = mob.level().getServer();
        KnownGuest guest = server == null ? null : of(server).read(host).get(mob.getUUID());
        return guest != null && guest.isRegular();
    }

    /** Notes down a finished meal, and gives the guest its name when it has just become a regular. */
    static void addMeal(Dinner dinner, Mob mob, ItemStack dish) {
        boolean wasRegular = isRegularOf(mob, dinner.host());
        of(mob.level().getServer()).write(dinner.host(), book -> {
            KnownGuest guest = book.addMeal(mob, id(dish), Dinners.tonight(dinner.level()), HostsConfig.VISITS_TO_BECOME_REGULAR.get());
            if (!wasRegular && guest.isRegular()) {
                guest.regular().get().applyTo(mob);
                tell(dinner.level(), dinner.host(), Component.translatable("hostsdelight.regular.new", guest.displayName(), guest.type().getDescription()));
            }
        });
    }

    static void addInsult(Dinner dinner, GuestType type, ItemStack dish) {
        of(dinner.level().getServer()).write(dinner.host(), book -> book.addInsult(type.id(), id(dish)));
    }

    /** Crosses out a guest whom this host has hit. If it ever comes back, it does so as a stranger. */
    static void strikeOff(Mob mob, Player host) {
        MinecraftServer server = mob.level().getServer();
        if (server == null || of(server).read(host.getUUID()).get(mob.getUUID()) == null) {
            return;
        }
        of(server).write(host.getUUID(), book -> {
            KnownGuest guest = book.strikeOff(mob.getUUID());
            if (guest != null && guest.isRegular()) {
                mob.setCustomNameVisible(false);
                host.sendSystemMessage(Component.translatable("hostsdelight.regular.lost", guest.displayName()));
            }
        });
    }

    /** A guest killed by any player is gone for good, no matter whose guest it was. */
    static void bury(Mob mob) {
        Guestbooks all = of(mob.level().getServer());
        all.books.forEach((host, book) -> {
            KnownGuest guest = book.strikeOff(mob.getUUID());
            if (guest != null) {
                all.setDirty();
                if (guest.isRegular()) {
                    tell((ServerLevel) mob.level(), host, Component.translatable("hostsdelight.regular.lost", guest.displayName()));
                }
            }
        });
    }

    /** A guest who died any other way can come again, even if a name tag had kept it around until now. */
    static void mourn(Mob mob) {
        Guestbooks all = of(mob.level().getServer());
        all.books.values().forEach(book -> {
            if (book.unsettle(mob.getUUID())) {
                all.setDirty();
            }
        });
    }

    static Identifier id(ItemStack dish) {
        return BuiltInRegistries.ITEM.getKey(dish.getItem());
    }

    private static void tell(ServerLevel level, UUID host, Component message) {
        @Nullable ServerPlayer player = level.getServer().getPlayerList().getPlayer(host);
        if (player != null) {
            player.sendSystemMessage(message);
        }
    }
}
