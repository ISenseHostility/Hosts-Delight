package hostsdelight.network;

import hostsdelight.HostsDelight;
import hostsdelight.client.GuestbookScreen;
import hostsdelight.guest.Guestbook;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Sends a host their guestbook, to be opened on their screen. */
public record OpenGuestbookPayload(Guestbook book, int visitsToBecomeRegular) implements CustomPacketPayload {
    public static final Type<OpenGuestbookPayload> TYPE = new Type<>(HostsDelight.id("open_guestbook"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenGuestbookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecWithRegistries(Guestbook.CODEC), OpenGuestbookPayload::book,
            ByteBufCodecs.VAR_INT, OpenGuestbookPayload::visitsToBecomeRegular,
            OpenGuestbookPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        // The screen is only touched when a packet arrives, which never happens on a dedicated server.
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) -> GuestbookScreen.open(payload));
    }

    @Override
    public Type<OpenGuestbookPayload> type() {
        return TYPE;
    }
}
