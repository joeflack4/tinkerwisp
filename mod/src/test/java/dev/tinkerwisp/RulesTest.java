package dev.tinkerwisp;

import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.Catalogue;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.ResultPayload;
import dev.tinkerwisp.server.Permissions;
import dev.tinkerwisp.server.Result;
import dev.tinkerwisp.server.ServerConfig;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    @Test
    void whoMayAsk() {
        assertTrue(Permissions.mayUse(true, false, false));
        assertTrue(Permissions.mayUse(false, true, false));
        assertTrue(Permissions.mayUse(false, false, true));
        assertFalse(Permissions.mayUse(false, false, false));
    }

    @Test
    void cheatsInSurvivalNeedAnOperatorOrCheats() {
        assertTrue(Permissions.mayCheat(true, false, false));
        assertTrue(Permissions.mayCheat(false, true, false));
        assertTrue(Permissions.mayCheat(false, false, true));
        assertFalse(Permissions.mayCheat(false, false, false));
    }

    @Test
    void configIsWrittenAndRead(@TempDir Path dir) throws IOException {
        ServerConfig fresh = ServerConfig.load(dir);
        assertFalse(fresh.allowEveryone);
        assertEquals(6000, fresh.maxBlocks);
        assertTrue(Files.exists(dir.resolve(ServerConfig.FILE)));
        Files.writeString(dir.resolve(ServerConfig.FILE), "{\"allowEveryone\":true,\"maxBlocks\":999999}");
        ServerConfig edited = ServerConfig.load(dir);
        assertTrue(edited.allowEveryone);
        assertEquals(6000, edited.maxBlocks);
        assertTrue(edited.enableGive);
        Files.writeString(dir.resolve(ServerConfig.FILE), "{nonsense");
        assertFalse(ServerConfig.load(dir).allowEveryone);
    }

    @Test
    void packetsRoundTrip() {
        ActPayload act = new ActPayload("t1",
                List.of(new Call("build", Map.of("structure", "house")), new Call("undo", Map.of())));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ActPayload.CODEC.encode(buf, act);
        assertEquals(act, ActPayload.CODEC.decode(buf));

        ResultPayload result = new ResultPayload("t1",
                List.of(Result.done("build", "small", "house").entry(), Result.fail("too_fast").entry()));
        ResultPayload.CODEC.encode(buf, result);
        assertEquals(result, ResultPayload.CODEC.decode(buf));
    }

    @Test
    void oversizedPacketsAreRefused() {
        rejects(buf -> buf.writeUtf("x".repeat(65)));
        rejects(buf -> {
            buf.writeUtf("t");
            buf.writeVarInt(3);
        });
        rejects(buf -> {
            buf.writeUtf("t");
            buf.writeVarInt(1);
            buf.writeUtf("build");
            buf.writeVarInt(5);
        });
        rejects(buf -> {
            buf.writeUtf("t");
            buf.writeVarInt(1);
            buf.writeUtf("x".repeat(33));
        });
    }

    private static void rejects(java.util.function.Consumer<FriendlyByteBuf> write) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        write.accept(buf);
        assertThrows(RuntimeException.class, () -> ActPayload.CODEC.decode(buf));
    }

    @Test
    void everyResultHasWords() {
        for (String code : List.of("in_the_way", "not_allowed", "too_fast", "nothing_to_undo", "bad_call",
                "too_far", "too_big", "nothing_to_do", "turned_off", "error")) {
            String key = Result.fail(code).key();
            assertNotEquals(key, Result.fail(code).message().getString(), code);
        }
        List<String> done = new java.util.ArrayList<>(Catalogue.get().actions().keySet());
        done.add("undo_some");
        for (String action : done) {
            Result result = Result.done(action, "a", "b");
            assertNotEquals(result.key(), result.message().getString(), action);
        }
    }
}
