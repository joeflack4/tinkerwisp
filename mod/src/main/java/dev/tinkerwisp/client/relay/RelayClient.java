package dev.tinkerwisp.client.relay;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.catalogue.Catalogue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Talks to the relay as docs/protocol.md says. Everything runs on one background thread. The pass is
 * kept in memory only, and nothing here is logged.
 */
public final class RelayClient implements RelayApi {
    static final int MAX_BODY = 4096;
    static final int MAX_TEXT = 300;
    static final int MAX_SUMMARY = 200;
    static final int MAX_REPLY = 200;
    private static final Pattern NONCE = Pattern.compile("[0-9a-f]{32}");

    private final URI base;
    private final Joiner joiner;
    private final Supplier<String> name;
    private final Duration timeout;
    private final HttpClient http;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "tinkerwisp-relay");
        thread.setDaemon(true);
        return thread;
    });
    private final CallValidator validator = new CallValidator(Catalogue.get());

    // Only touched on the worker thread.
    private String pass;
    private long passExpiresAt;
    private Integer remaining;

    public RelayClient(URI base, Joiner joiner, Supplier<String> name) {
        this(base, joiner, name, Duration.ofSeconds(8));
    }

    /** With a shorter wait, for tests. */
    public RelayClient(URI base, Joiner joiner, Supplier<String> name, Duration timeout) {
        this.base = base;
        this.joiner = joiner;
        this.name = name;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /** The address, if it may be used: https, or plain http to this computer only. */
    public static Optional<URI> allowed(String address) {
        try {
            URI uri = URI.create(address.trim().replaceAll("/+$", ""));
            String host = uri.getHost();
            if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null) return Optional.empty();
            boolean local = host.equals("localhost") || host.equals("127.0.0.1");
            boolean ok = "https".equalsIgnoreCase(uri.getScheme())
                    || local && "http".equalsIgnoreCase(uri.getScheme());
            return ok ? Optional.of(uri) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static String serverId(String nonce) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(sha1.digest(("tinkerwisp:" + nonce).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Ends the turn early with a code. */
    private static final class Failure extends Exception {
        final RelayError error;
        final int retryAfter;

        Failure(RelayError error, int retryAfter) {
            super(error.name(), null, false, false);
            this.error = error;
            this.retryAfter = retryAfter;
        }

        Failure(RelayError error) {
            this(error, 0);
        }
    }

    @Override
    public CompletableFuture<TurnOutcome> turn(String text, String summary, boolean canUndo) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return takeTurn(text, summary, canUndo);
            } catch (Failure failure) {
                return TurnOutcome.failed(failure.error, failure.retryAfter);
            } catch (RuntimeException e) {
                return TurnOutcome.failed(RelayError.UNAVAILABLE, 0);
            }
        }, worker);
    }

    private TurnOutcome takeTurn(String text, String summary, boolean canUndo) throws Failure {
        JsonObject context = new JsonObject();
        context.addProperty("summary", clip(summary, MAX_SUMMARY));
        context.addProperty("canUndo", canUndo);
        JsonObject body = new JsonObject();
        body.addProperty("text", clip(text, MAX_TEXT));
        body.add("context", context);

        boolean fresh = pass == null || System.nanoTime() > passExpiresAt;
        if (fresh) newPass();
        JsonObject answer;
        try {
            answer = post("/v1/turn", body, pass);
        } catch (Failure failure) {
            if (failure.error != RelayError.NOT_VERIFIED) throw failure;
            pass = null;
            // The relay turned the pass down before looking at the turn: get one new pass and send it then.
            newPass();
            answer = post("/v1/turn", body, pass);
        }
        return read(answer);
    }

    private TurnOutcome read(JsonObject answer) throws Failure {
        try {
            String turnId = answer.get("turnId").getAsString();
            String kind = answer.get("kind").getAsString();
            if (!List.of("act", "chat", "clarify", "blocked").contains(kind)) throw new Failure(RelayError.UNAVAILABLE);
            List<Call> calls = new ArrayList<>();
            int asked = 0;
            if (kind.equals("act")) {
                for (JsonElement element : answer.getAsJsonArray("calls")) {
                    if (asked == 2) break;
                    asked++;
                    call(element).flatMap(validator::validate).ifPresent(calls::add);
                }
            }
            if (answer.has("remaining")) remaining = answer.get("remaining").getAsInt();
            String reply = answer.has("reply") ? clean(answer.get("reply").getAsString()) : "";
            return new TurnOutcome(null, 0, turnId, kind, List.copyOf(calls), asked,
                    reply.isEmpty() ? null : reply, remaining);
        } catch (Failure failure) {
            throw failure;
        } catch (RuntimeException e) {
            throw new Failure(RelayError.UNAVAILABLE);
        }
    }

    private static Optional<Call> call(JsonElement element) {
        try {
            JsonObject object = element.getAsJsonObject();
            Map<String, String> params = new LinkedHashMap<>();
            if (object.has("params")) {
                for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject("params").entrySet()) {
                    params.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
            return Optional.of(new Call(object.get("action").getAsString(), params));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Plain text only: no formatting codes or control characters. */
    static String clean(String reply) {
        return clip(reply.replaceAll("\u00a7.?", "").replaceAll("\\p{Cntrl}", " ").trim(), MAX_REPLY);
    }

    private static String clip(String s, int max) {
        if (s.length() <= max) return s;
        // Never cut a surrogate pair in two.
        int end = Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max;
        return s.substring(0, end);
    }

    private void newPass() throws Failure {
        String player = name.get();
        JsonObject who = new JsonObject();
        who.addProperty("name", player);
        String nonce = string(post("/v1/challenge", who, null), "nonce");
        if (!NONCE.matcher(nonce).matches()) throw new Failure(RelayError.UNAVAILABLE);
        try {
            joiner.join(serverId(nonce));
        } catch (Exception e) {
            // The message could mention the account, so it is dropped.
            throw new Failure(RelayError.NOT_VERIFIED);
        }
        who.addProperty("nonce", nonce);
        JsonObject session = post("/v1/session", who, null);
        pass = string(session, "token");
        try {
            long seconds = Math.clamp(session.get("expiresIn").getAsLong(), 60, 86400);
            passExpiresAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds - 30);
            remaining = session.get("remaining").getAsInt();
        } catch (RuntimeException e) {
            throw new Failure(RelayError.UNAVAILABLE);
        }
    }

    private static String string(JsonObject object, String field) throws Failure {
        try {
            return object.get(field).getAsString();
        } catch (RuntimeException e) {
            throw new Failure(RelayError.UNAVAILABLE);
        }
    }

    @Override
    public CompletableFuture<Integer> result(String turnId, int done, int failed) {
        return CompletableFuture.supplyAsync(() -> {
            if (pass == null) return null;
            JsonObject body = new JsonObject();
            body.addProperty("turnId", turnId);
            body.addProperty("done", done);
            body.addProperty("failed", failed);
            try {
                remaining = post("/v1/result", body, pass).get("remaining").getAsInt();
                return remaining;
            } catch (Failure | RuntimeException e) {
                return null;
            }
        }, worker);
    }

    private JsonObject post(String path, JsonObject body, String bearer) throws Failure {
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BODY) throw new Failure(RelayError.BAD_REQUEST);
        HttpResponse<byte[]> response;
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes));
            if (bearer != null) request.header("Authorization", "Bearer " + bearer);
            CompletableFuture<HttpResponse<byte[]>> future = http.sendAsync(request.build(), limited());
            try {
                // The request's own timeout stops at the headers; this covers the body too.
                response = future.orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS).join();
            } finally {
                future.cancel(true);
            }
        } catch (CompletionException e) {
            throw new Failure(e.getCause() instanceof BodyTooLarge
                    || e.getCause() != null && e.getCause().getCause() instanceof BodyTooLarge
                    ? RelayError.UNAVAILABLE : RelayError.OFFLINE);
        } catch (IllegalArgumentException e) {
            throw new Failure(RelayError.UNAVAILABLE);
        }
        JsonObject json = null;
        try {
            json = JsonParser.parseString(new String(response.body(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException ignored) {
            // Not JSON; judged by the status alone.
        }
        if (response.statusCode() == 200) {
            if (json == null) throw new Failure(RelayError.UNAVAILABLE);
            return json;
        }
        throw failure(response.statusCode(), json);
    }

    private static Failure failure(int status, JsonObject json) {
        RelayError error = null;
        int retryAfter = 0;
        try {
            error = RelayError.valueOf(json.get("error").getAsString().toUpperCase(java.util.Locale.ROOT));
            if (json.has("retryAfter")) retryAfter = json.get("retryAfter").getAsInt();
        } catch (RuntimeException ignored) {
            // No readable code.
        }
        if (error == null || error == RelayError.OFFLINE) {
            error = switch (status) {
                case 400 -> RelayError.BAD_REQUEST;
                case 401 -> RelayError.NOT_VERIFIED;
                case 402 -> RelayError.FREE_USED_UP;
                case 429 -> RelayError.SLOW_DOWN;
                default -> RelayError.UNAVAILABLE;
            };
        }
        return new Failure(error, retryAfter);
    }

    private static final class BodyTooLarge extends IOException {
    }

    private static HttpResponse.BodyHandler<byte[]> limited() {
        return info -> {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            return HttpResponse.BodySubscribers.mapping(HttpResponse.BodySubscribers.ofByteArrayConsumer(chunk ->
                    chunk.ifPresent(bytes -> {
                        if (out.size() + bytes.length > MAX_BODY) {
                            throw new java.io.UncheckedIOException(new BodyTooLarge());
                        }
                        out.writeBytes(bytes);
                    })), ignored -> out.toByteArray());
        };
    }
}
