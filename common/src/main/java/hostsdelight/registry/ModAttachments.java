package hostsdelight.registry;

import com.mojang.serialization.Codec;
import hostsdelight.HostsDelight;
import hostsdelight.guest.GuestState;
import java.util.List;

public final class ModAttachments {
    /** Where a mob is in its evening: invited, seated, leaving, and so on. */
    public static final Attachment<GuestState> GUEST = new Attachment<>(HostsDelight.MOD_ID + ":guest", GuestState.CODEC, GuestState.NONE, false);

    /** The last night on which a player had the Warden over, counted in days. */
    public static final Attachment<Long> LAST_WARDEN_FEAST = new Attachment<>(HostsDelight.MOD_ID + ":last_warden_feast", Codec.LONG, -1L, true);

    public static final List<Attachment<?>> ALL = List.of(GUEST, LAST_WARDEN_FEAST);

    private ModAttachments() {
    }
}
