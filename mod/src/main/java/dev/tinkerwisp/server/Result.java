package dev.tinkerwisp.server;

import com.google.gson.JsonParser;
import dev.tinkerwisp.common.net.ResultPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** How one call went. The message is a translation key and its arguments. */
public record Result(boolean ok, String code, String key, List<String> args) {
    public static Result done(String action, Object... args) {
        return new Result(true, "done", "tinkerwisp.result.done." + action, strings(args));
    }

    public static Result fail(String code) {
        return new Result(false, code, "tinkerwisp.result." + code, List.of());
    }

    private static List<String> strings(Object[] args) {
        return java.util.Arrays.stream(args).map(String::valueOf).toList();
    }

    /** With the English text as a fallback, for the server console and clients without the mod. */
    public MutableComponent message() {
        return Component.translatableWithFallback(key, English.of(key), args.toArray());
    }

    public ResultPayload.Entry entry() {
        return new ResultPayload.Entry(ok, code, key, args);
    }

    static final class English {
        private static final com.google.gson.JsonObject LANG = load();

        static String of(String key) {
            return LANG.has(key) ? LANG.get(key).getAsString() : key;
        }

        private static com.google.gson.JsonObject load() {
            try (InputStream in = Result.class.getResourceAsStream("/assets/tinkerwisp/lang/en_us.json")) {
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
    }
}
