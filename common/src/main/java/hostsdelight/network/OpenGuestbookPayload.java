package hostsdelight.network;

import hostsdelight.HostsDelight;
import hostsdelight.guest.Guestbook;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Sends a host their guestbook, to be opened on their screen. */
public record OpenGuestbookPayload(Guestbook book, int visitsToBecomeRegular) {
    public static final ResourceLocation ID = HostsDelight.id("open_guestbook");

    @SuppressWarnings("deprecation") // Slower than writing it out by hand, but nobody opens a book that often.
    public FriendlyByteBuf write() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeWithCodec(NbtOps.INSTANCE, Guestbook.CODEC, book);
        buffer.writeVarInt(visitsToBecomeRegular);
        return buffer;
    }

    @SuppressWarnings("deprecation")
    public static OpenGuestbookPayload read(FriendlyByteBuf buffer) {
        return new OpenGuestbookPayload(buffer.readWithCodec(NbtOps.INSTANCE, Guestbook.CODEC), buffer.readVarInt());
    }
}
