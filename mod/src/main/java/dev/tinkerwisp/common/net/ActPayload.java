package dev.tinkerwisp.common.net;

import dev.tinkerwisp.common.catalogue.Call;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client to server: please do these calls. */
public record ActPayload(String turnId, List<Call> calls) implements CustomPacketPayload {
    public static final int MAX_TURN_ID = 64;
    public static final int MAX_CALLS = 2;
    public static final int MAX_PARAMS = 4;
    public static final int MAX_WORD = 32;

    public static final Type<ActPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("tinkerwisp", "act"));
    public static final StreamCodec<FriendlyByteBuf, ActPayload> CODEC = StreamCodec.of(ActPayload::write, ActPayload::read);

    private static void write(FriendlyByteBuf buf, ActPayload payload) {
        if (payload.calls.size() > MAX_CALLS) throw new EncoderException("Too many calls");
        buf.writeUtf(payload.turnId, MAX_TURN_ID);
        buf.writeVarInt(payload.calls.size());
        for (Call call : payload.calls) {
            if (call.params().size() > MAX_PARAMS) throw new EncoderException("Too many parameters");
            buf.writeUtf(call.action(), MAX_WORD);
            buf.writeVarInt(call.params().size());
            call.params().forEach((key, value) -> {
                buf.writeUtf(key, MAX_WORD);
                buf.writeUtf(value, MAX_WORD);
            });
        }
    }

    private static ActPayload read(FriendlyByteBuf buf) {
        String turnId = buf.readUtf(MAX_TURN_ID);
        int count = bounded(buf.readVarInt(), MAX_CALLS);
        List<Call> calls = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String action = buf.readUtf(MAX_WORD);
            int size = bounded(buf.readVarInt(), MAX_PARAMS);
            Map<String, String> params = new LinkedHashMap<>();
            for (int j = 0; j < size; j++) params.put(buf.readUtf(MAX_WORD), buf.readUtf(MAX_WORD));
            calls.add(new Call(action, params));
        }
        return new ActPayload(turnId, List.copyOf(calls));
    }

    private static int bounded(int n, int max) {
        if (n < 0 || n > max) throw new DecoderException("Count out of range: " + n);
        return n;
    }

    @Override
    public Type<ActPayload> type() {
        return TYPE;
    }
}
