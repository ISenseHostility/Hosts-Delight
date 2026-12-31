package hostsdelight.guest;

import hostsdelight.HostsDelight;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The advancements for hosts. Their files are in data/hostsdelight/advancement/host, and this ticks off what they ask for.
 * Nearly all of it is in the {@link Guestbook}, so that dinners from before there were advancements count as well.
 */
public final class Milestones {
    /** Gives a host everything that their guestbook proves. Those who are not in the game get it the next time. */
    static void check(MinecraftServer server, UUID host) {
        ServerPlayer player = server.getPlayerList().getPlayer(host);
        if (player != null) {
            check(player);
        }
    }

    public static void check(ServerPlayer host) {
        Guestbook book = Guestbooks.of(host.level().getServer()).read(host.getUUID());
        for (GuestType type : GuestType.values()) {
            checkKind(host, book, type.id());
        }
        checkKind(host, book, Guestbook.WARDEN);
        if (book.guests().stream().anyMatch(KnownGuest::isRegular)) {
            award(host, "first_regular", "regular");
        }
    }

    private static void checkKind(ServerPlayer host, Guestbook book, String kind) {
        if (book.page(kind).visits() > 0) {
            award(host, "first_dinner", "dinner");
            award(host, "every_guest", kind);
        }
    }

    /** For a host whose Warden heard nothing from beginning to end. */
    static void silentFeast(MinecraftServer server, UUID host) {
        ServerPlayer player = server.getPlayerList().getPlayer(host);
        if (player != null) {
            award(player, "silent_feast", "silence");
        }
    }

    /** Does nothing if the player has it already, or if a data pack took the advancement out. */
    private static void award(ServerPlayer player, String advancement, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(HostsDelight.id("host/" + advancement));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    private Milestones() {
    }
}
