package dev.tinkerwisp.common.catalogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** The actions and their closed choices, read from shared/catalogue.json (copied into the jar). */
public final class Catalogue {
    public static final String RESOURCE = "/tinkerwisp/catalogue.json";

    /** @param def the value used when none is given, or null if one must be given */
    public record Param(Set<String> options, String def) {
    }

    public record Action(String id, Map<String, Param> params) {
    }

    private static Catalogue instance;
    private final Map<String, Action> actions;

    private Catalogue(Map<String, Action> actions) {
        this.actions = actions;
    }

    public static synchronized Catalogue get() {
        if (instance == null) {
            try (InputStream in = Catalogue.class.getResourceAsStream(RESOURCE)) {
                if (in == null) throw new IllegalStateException("Missing " + RESOURCE);
                instance = parse(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return instance;
    }

    public static Catalogue parse(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        if (root.get("version").getAsInt() != 1) throw new IllegalStateException("Unknown catalogue version");
        Map<String, Action> actions = new LinkedHashMap<>();
        for (JsonElement element : root.getAsJsonArray("actions")) {
            JsonObject action = element.getAsJsonObject();
            Map<String, Param> params = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : action.getAsJsonObject("params").entrySet()) {
                JsonObject param = entry.getValue().getAsJsonObject();
                Set<String> options = new LinkedHashSet<>();
                for (JsonElement option : param.getAsJsonArray("options")) {
                    options.add(option.getAsJsonObject().get("id").getAsString());
                }
                String def = param.has("default") ? param.get("default").getAsString() : null;
                if (def != null && !options.contains(def)) throw new IllegalStateException("Bad default " + def);
                params.put(entry.getKey(), new Param(Collections.unmodifiableSet(options), def));
            }
            String id = action.get("id").getAsString();
            actions.put(id, new Action(id, Collections.unmodifiableMap(params)));
        }
        return new Catalogue(Collections.unmodifiableMap(actions));
    }

    public Map<String, Action> actions() {
        return actions;
    }

    public Set<String> options(String action, String param) {
        return actions.get(action).params().get(param).options();
    }
}
