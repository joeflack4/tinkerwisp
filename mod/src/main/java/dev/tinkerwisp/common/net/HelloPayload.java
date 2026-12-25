package dev.tinkerwisp.common.net;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: somebody is talking to Wisp, or calls it, or sends it away. */
public record HelloPayload(int op) implements CustomPacketPayload {
    public static final int HELLO = 0;
    public static final int COME = 1;
    public static final int DISMISS = 2;

    public static final Type<HelloPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("tinkerwisp", "hello"));
    public static final StreamCodec<FriendlyByteBuf, HelloPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeByte(payload.op), buf -> {
                int op = buf.readByte();
                if (op < HELLO || op > DISMISS) throw new DecoderException("Unknown request " + op);
                return new HelloPayload(op);
            });

    @Override
    public Type<HelloPayload> type() {
        return TYPE;
    }
}
