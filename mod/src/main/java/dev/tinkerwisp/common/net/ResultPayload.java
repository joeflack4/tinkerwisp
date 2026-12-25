package dev.tinkerwisp.common.net;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Server to client: how each call went. */
public record ResultPayload(String turnId, List<Entry> results) implements CustomPacketPayload {
    /** @param key a translation key, filled in with args */
    public record Entry(boolean ok, String code, String key, List<String> args) {
    }

    private static final int MAX_ENTRIES = 2;
    private static final int MAX_ARGS = 4;

    public static final Type<ResultPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("tinkerwisp", "result"));
    public static final StreamCodec<FriendlyByteBuf, ResultPayload> CODEC =
            StreamCodec.of(ResultPayload::write, ResultPayload::read);

    private static void write(FriendlyByteBuf buf, ResultPayload payload) {
        buf.writeUtf(payload.turnId, ActPayload.MAX_TURN_ID);
        buf.writeVarInt(payload.results.size());
        for (Entry entry : payload.results) {
            buf.writeBoolean(entry.ok);
            buf.writeUtf(entry.code, 32);
            buf.writeUtf(entry.key, 128);
            buf.writeVarInt(entry.args.size());
            entry.args.forEach(arg -> buf.writeUtf(arg, 64));
        }
    }

    private static ResultPayload read(FriendlyByteBuf buf) {
        String turnId = buf.readUtf(ActPayload.MAX_TURN_ID);
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) throw new DecoderException("Count out of range: " + count);
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            boolean ok = buf.readBoolean();
            String code = buf.readUtf(32);
            String key = buf.readUtf(128);
            int size = buf.readVarInt();
            if (size < 0 || size > MAX_ARGS) throw new DecoderException("Count out of range: " + size);
            List<String> args = new ArrayList<>(size);
            for (int j = 0; j < size; j++) args.add(buf.readUtf(64));
            entries.add(new Entry(ok, code, key, List.copyOf(args)));
        }
        return new ResultPayload(turnId, List.copyOf(entries));
    }

    @Override
    public Type<ResultPayload> type() {
        return TYPE;
    }
}
