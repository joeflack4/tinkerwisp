package dev.tinkerwisp;

import dev.tinkerwisp.client.relay.RelayClient;
import dev.tinkerwisp.client.relay.TurnOutcome;
import dev.tinkerwisp.common.catalogue.Call;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Against a real relay on this computer with RELAY_DEV_ACCOUNTS=1. Uses the real model: two turns. */
@Tag("relayIntegration")
class RelayIntegrationTest {
    @Test
    void buildsAndUndoesThroughTheRealRelay() {
        String address = System.getProperty("tinkerwisp.relayUrl", "http://127.0.0.1:8787");
        // Dev accounts need no join with Mojang.
        RelayClient client = new RelayClient(RelayClient.allowed(address).orElseThrow(), id -> { }, () -> "WispTester");

        TurnOutcome build = client.turn("build me a small house here", "Daytime. Clear weather. Last build: none.",
                false).join();
        print("build me a small house here", build);
        assertNull(build.error());
        assertEquals("act", build.kind());
        Call call = build.calls().getFirst();
        assertEquals("build", call.action());
        assertEquals("house", call.param("structure"));
        assertEquals("small", call.param("size"));
        Integer left = client.result(build.turnId(), 1, 0).join();
        System.out.println("after result: remaining " + left);
        assertNotNull(left);

        TurnOutcome undo = client.turn("undo", "Daytime. Clear weather. Last build: small house.", true).join();
        print("undo", undo);
        assertNull(undo.error());
        assertEquals("undo", undo.calls().getFirst().action());
        client.result(undo.turnId(), 1, 0).join();
    }

    private static void print(String said, TurnOutcome outcome) {
        System.out.println("\"" + said + "\" -> error=" + outcome.error() + " kind=" + outcome.kind()
                + " calls=" + outcome.calls() + " reply=" + outcome.reply() + " remaining=" + outcome.remaining());
    }
}
