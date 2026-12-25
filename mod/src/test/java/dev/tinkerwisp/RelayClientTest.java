package dev.tinkerwisp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import dev.tinkerwisp.client.relay.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RelayClientTest {
    private record Reply(int status, String body) {
    }

    private record Seen(String path, String auth, JsonObject body) {
    }

    private static final String NONCE = "0123456789abcdef0123456789abcdef";
    private static final String ACT = """
            {"turnId":"t1","kind":"act","reply":"One small house\\n\\u00a7ccoming up!","remaining":19,
             "calls":[{"action":"build","params":{"structure":"house","size":"small","material":"auto"}},
                      {"action":"explode","params":{}}]}""";

    private HttpServer server;
    private final List<Seen> seen = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Deque<Reply>> replies = new HashMap<>();
    private final List<String> joins = new ArrayList<>();
    private RelayClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.add(new Seen(path, exchange.getRequestHeaders().getFirst("Authorization"),
                    JsonParser.parseString(body).getAsJsonObject()));
            Deque<Reply> queue = replies.get(path);
            // The last answer for a path keeps being given.
            Reply reply = queue.size() > 1 ? queue.poll() : queue.peek();
            if (reply.status == 0) return; // never answers
            byte[] bytes = reply.body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        on("/v1/challenge", 200, "{\"nonce\":\"" + NONCE + "\"}");
        on("/v1/session", 200, "{\"token\":\"pass1\",\"expiresIn\":3600,\"remaining\":20}");
        client = client("http://127.0.0.1:" + server.getAddress().getPort(), joins::add);
    }

    private static RelayClient client(String address, Joiner joiner) {
        return new RelayClient(RelayClient.allowed(address).orElseThrow(), joiner, () -> "Tester");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void on(String path, int status, String body) {
        Deque<Reply> queue = new ArrayDeque<>();
        queue.add(new Reply(status, body));
        replies.put(path, queue);
    }

    private TurnOutcome turn() {
        return client.turn("build a house", "Daytime.", false).join();
    }

    private List<String> paths() {
        return seen.stream().map(Seen::path).toList();
    }

    @Test
    void provesTheAccountThenTakesTheTurnAndReports() {
        on("/v1/turn", 200, ACT);
        on("/v1/result", 200, "{\"remaining\":18}");
        TurnOutcome outcome = turn();
        assertNull(outcome.error());
        assertEquals("act", outcome.kind());
        assertEquals(1, outcome.calls().size(), "the unknown action is dropped");
        assertEquals(2, outcome.asked());
        assertEquals("One small house coming up!", outcome.reply());
        assertEquals(19, outcome.remaining());
        assertEquals(List.of("/v1/challenge", "/v1/session", "/v1/turn"), paths());
        assertEquals(List.of(RelayClient.serverId(NONCE)), joins);
        assertEquals("Tester", seen.get(0).body().get("name").getAsString());
        assertEquals(NONCE, seen.get(1).body().get("nonce").getAsString());
        assertEquals("Bearer pass1", seen.get(2).auth());
        assertEquals("build a house", seen.get(2).body().get("text").getAsString());
        assertEquals("Daytime.", seen.get(2).body().getAsJsonObject("context").get("summary").getAsString());

        assertEquals(18, client.result("t1", 1, 1).join());
        assertEquals(1, seen.get(3).body().get("done").getAsInt());
        turn();
        assertEquals(1, joins.size(), "the pass is kept");
    }

    @Test
    void serverIdIsTheSha1OfTheNonce() throws Exception {
        String expected = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1")
                .digest(("tinkerwisp:" + NONCE).getBytes(StandardCharsets.UTF_8)));
        assertEquals(expected, RelayClient.serverId(NONCE));
        assertEquals(40, expected.length());
    }

    @Test
    void renewsThePassOnce() {
        Deque<Reply> turns = new ArrayDeque<>();
        turns.add(new Reply(401, "{\"error\":\"not_verified\"}"));
        turns.add(new Reply(200, ACT));
        replies.put("/v1/turn", turns);
        assertNull(turn().error());
        assertEquals(2, joins.size());

        on("/v1/turn", 401, "{\"error\":\"not_verified\"}");
        seen.clear();
        assertEquals(RelayError.NOT_VERIFIED, turn().error());
        assertEquals(2, paths().stream().filter("/v1/turn"::equals).count());
    }

    @Test
    void readsEveryErrorAndNeverRetries() {
        record Case(int status, String body, RelayError error) {
        }
        for (Case c : new Case[] {
                new Case(400, "{\"error\":\"bad_request\"}", RelayError.BAD_REQUEST),
                new Case(402, "{\"error\":\"free_used_up\"}", RelayError.FREE_USED_UP),
                new Case(429, "{\"error\":\"slow_down\",\"retryAfter\":12}", RelayError.SLOW_DOWN),
                new Case(503, "{\"error\":\"budget_spent\"}", RelayError.BUDGET_SPENT),
                new Case(503, "{\"error\":\"unavailable\"}", RelayError.UNAVAILABLE),
                new Case(500, "<html>oops</html>", RelayError.UNAVAILABLE),
                new Case(302, "", RelayError.UNAVAILABLE),
                new Case(200, "not json", RelayError.UNAVAILABLE),
                new Case(200, "{\"kind\":\"act\"}", RelayError.UNAVAILABLE),
                new Case(200, "{\"turnId\":\"t\",\"kind\":\"dance\"}", RelayError.UNAVAILABLE),
                new Case(200, "{\"x\":\"" + "y".repeat(5000) + "\"}", RelayError.UNAVAILABLE)}) {
            on("/v1/turn", c.status, c.body);
            seen.clear();
            TurnOutcome outcome = turn();
            assertEquals(c.error, outcome.error(), c.body);
            assertEquals(c.error == RelayError.SLOW_DOWN ? 12 : 0, outcome.retryAfter());
            assertEquals(1, paths().stream().filter("/v1/turn"::equals).count(), c.body);
        }
    }

    @Test
    void errorsWhileProvingTheAccountCountToo() {
        on("/v1/challenge", 429, "{\"error\":\"slow_down\",\"retryAfter\":60}");
        assertEquals(RelayError.SLOW_DOWN, turn().error());
        on("/v1/challenge", 200, "{\"nonce\":\"nope\"}");
        assertEquals(RelayError.UNAVAILABLE, turn().error());
        on("/v1/challenge", 200, "{\"nonce\":\"" + NONCE + "\"}");
        on("/v1/session", 401, "{\"error\":\"not_verified\"}");
        assertEquals(RelayError.NOT_VERIFIED, turn().error());
        assertFalse(paths().contains("/v1/turn"));
    }

    @Test
    void aRefusedJoinSendsNothingMore() {
        client = client("http://localhost:" + server.getAddress().getPort(), id -> {
            throw new IOException("refused");
        });
        assertEquals(RelayError.NOT_VERIFIED, turn().error());
        assertEquals(List.of("/v1/challenge"), paths());
    }

    @Test
    void givesUpWhenNobodyAnswers() {
        on("/v1/turn", 0, "");
        client = new RelayClient(RelayClient.allowed("http://127.0.0.1:" + server.getAddress().getPort())
                .orElseThrow(), joins::add, () -> "Tester", java.time.Duration.ofSeconds(1));
        assertEquals(RelayError.OFFLINE, turn().error());
        server.stop(0);
        assertEquals(RelayError.OFFLINE,
                client("http://127.0.0.1:1", id -> { }).turn("hi", "", false).join().error());
    }

    @Test
    void onlySafeAddresses() {
        for (String good : new String[] {"https://example.com", "http://localhost:8787", "http://127.0.0.1:8787/"}) {
            assertTrue(RelayClient.allowed(good).isPresent(), good);
        }
        for (String bad : new String[] {"http://example.com", "ftp://localhost", "localhost:8787", "",
                "https://a@b.com", "http://localhost.evil.com", "not a url"}) {
            assertTrue(RelayClient.allowed(bad).isEmpty(), bad);
        }
    }

    @Test
    void settingsKeepTheAnswerAndTheAddress(@TempDir Path dir) throws IOException {
        ClientSettings settings = ClientSettings.load(dir);
        assertNull(settings.online());
        assertEquals(ClientSettings.DEFAULT_RELAY, settings.relayUrl());
        assertTrue(settings.online(true));
        assertEquals(Boolean.TRUE, ClientSettings.load(dir).online());
        Files.writeString(dir.resolve(ClientSettings.FILE), "{\"relayUrl\":\"http://localhost:1\",\"online\":false}");
        settings = ClientSettings.load(dir);
        assertEquals("http://localhost:1", settings.relayUrl());
        settings.online(true);
        assertEquals("http://localhost:1", ClientSettings.load(dir).relayUrl());
        System.setProperty(ClientSettings.PROPERTY, "http://localhost:2");
        try {
            assertEquals("http://localhost:2", settings.relayUrl());
        } finally {
            System.clearProperty(ClientSettings.PROPERTY);
        }
        Files.writeString(dir.resolve(ClientSettings.FILE), "{broken");
        assertNull(ClientSettings.load(dir).online());
    }
}
