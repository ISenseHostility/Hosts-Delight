package hostsdelight.registry;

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

    private ModAttachments() {
    }
}
