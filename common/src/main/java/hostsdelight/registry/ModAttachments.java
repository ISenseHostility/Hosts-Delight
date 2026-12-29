package hostsdelight.registry;

import com.mojang.serialization.Codec;
import hostsdelight.HostsDelight;
import hostsdelight.guest.GuestState;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HostsDelight.MOD_ID);

    /** Where a mob is in its evening: invited, seated, leaving, and so on. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GuestState>> GUEST = ATTACHMENTS.register("guest",
            () -> AttachmentType.builder(() -> GuestState.NONE).serialize(GuestState.CODEC, state -> state != GuestState.NONE).build());

    /** The last night on which a player had the Warden over, counted in days. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_WARDEN_FEAST = ATTACHMENTS.register("last_warden_feast",
            () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG).copyOnDeath().build());

    private ModAttachments() {
    }
}
