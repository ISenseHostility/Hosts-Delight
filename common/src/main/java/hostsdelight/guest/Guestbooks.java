package hostsdelight.guest;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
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
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Every host's {@link Guestbook}, saved with the world. */
public final class Guestbooks extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Codec<Map<UUID, Guestbook>> BOOKS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Guestbook.CODEC);
    public static final Codec<Guestbooks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BOOKS.fieldOf("books").forGetter(saved -> saved.books),
            Codec.BOOL.optionalFieldOf("has_old_books", false).forGetter(saved -> saved.hasOldBooks)
    ).apply(instance, Guestbooks::new));
    private static final SavedDataType<Guestbooks> TYPE = new SavedDataType<>(HostsDelight.id("guestbooks"), Guestbooks::new, CODEC, null);
    /** Where the guestbooks of a world were before Minecraft 26. */
    private static final String OLD_FILE = "data/hostsdelight_guestbooks.dat";

    private final Map<UUID, Guestbook> books = new HashMap<>();
    /** Whether the books from {@link #OLD_FILE} are among these. That file stays where it is. */
    private boolean hasOldBooks;
    private boolean lookedForOldBooks;

    public Guestbooks() {
    }

    private Guestbooks(Map<UUID, Guestbook> books, boolean hasOldBooks) {
        this.books.putAll(books);
        this.hasOldBooks = hasOldBooks;
    }

    public static Guestbooks of(MinecraftServer server) {
        Guestbooks all = server.getDataStorage().computeIfAbsent(TYPE);
        if (!all.lookedForOldBooks) {
            all.lookedForOldBooks = true;
            all.addOldBooks(server.getWorldPath(LevelResource.ROOT).resolve(OLD_FILE));
        }
        return all;
    }

    /** Takes over the guestbooks of a world from Minecraft 1.20.1 or 1.21.1. Whatever has been written since then is kept too. */
    public void addOldBooks(Path file) {
        if (hasOldBooks || !Files.exists(file)) {
            return;
        }
        try {
            CompoundTag saved = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data").getCompoundOrEmpty("books");
            BOOKS.parse(NbtOps.INSTANCE, saved).resultOrPartial(problem -> LOGGER.error("Could not read all guestbooks in {}: {}", file, problem))
                    .ifPresent(old -> old.forEach((host, book) -> books.merge(host, book, (now, before) -> now.continuing(before))));
            hasOldBooks = true;
            setDirty();
        } catch (Exception exception) {
            LOGGER.error("Could not read the guestbooks in {}", file, exception);
        }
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
        Milestones.check(mob.level().getServer(), dinner.host());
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
