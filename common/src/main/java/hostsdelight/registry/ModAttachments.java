package hostsdelight.registry;

import com.mojang.serialization.Codec;
import hostsdelight.Platform;
import hostsdelight.guest.GuestState;

public final class ModAttachments {
    /** Where a mob is in its evening: invited, seated, leaving, and so on. */
    public static final Platform.Attachment<GuestState> GUEST = Platform.INSTANCE.attachment("guest", GuestState.CODEC, GuestState.NONE, false);

    /** The last night on which a player had the Warden over, counted in days. */
    public static final Platform.Attachment<Long> LAST_WARDEN_FEAST = Platform.INSTANCE.attachment("last_warden_feast", Codec.LONG, -1L, true);

    public static void register() {
    }

    private ModAttachments() {
    }
}
