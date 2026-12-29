package hostsdelight.network;

import hostsdelight.HostsDelight;
import hostsdelight.guest.Guestbook;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sends a host their guestbook, to be opened on their screen. */
public record OpenGuestbookPayload(Guestbook book, int visitsToBecomeRegular) implements CustomPacketPayload {
    public static final Type<OpenGuestbookPayload> TYPE = new Type<>(HostsDelight.id("open_guestbook"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenGuestbookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecWithRegistries(Guestbook.CODEC), OpenGuestbookPayload::book,
            ByteBufCodecs.VAR_INT, OpenGuestbookPayload::visitsToBecomeRegular,
            OpenGuestbookPayload::new);

    @Override
    public Type<OpenGuestbookPayload> type() {
        return TYPE;
    }
}
