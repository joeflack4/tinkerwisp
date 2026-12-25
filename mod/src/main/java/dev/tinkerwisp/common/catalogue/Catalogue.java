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
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The actions and their closed choices, read from shared/catalogue.json (copied into the jar). */
public final class Catalogue {
    public static final String RESOURCE = "/tinkerwisp/catalogue.json";

    /**
     * @param def   the value used when none is given, or null if one must be given
     * @param words for each option, the words people use for it (its label and hints)
     */
    public record Param(Set<String> options, String def, Map<String, List<String>> words) {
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
                Map<String, List<String>> words = new LinkedHashMap<>();
                for (JsonElement element2 : param.getAsJsonArray("options")) {
                    JsonObject option = element2.getAsJsonObject();
                    String optionId = option.get("id").getAsString();
                    options.add(optionId);
                    words.put(optionId, words(option));
                }
                String def = param.has("default") ? param.get("default").getAsString() : null;
                if (def != null && !options.contains(def)) throw new IllegalStateException("Bad default " + def);
                params.put(entry.getKey(), new Param(Collections.unmodifiableSet(options), def, Collections.unmodifiableMap(words)));
            }
            String id = action.get("id").getAsString();
            actions.put(id, new Action(id, Collections.unmodifiableMap(params)));
        }
        return new Catalogue(Collections.unmodifiableMap(actions));
    }

    private static List<String> words(JsonObject option) {
        List<String> out = new ArrayList<>();
        out.add(option.get("label").getAsString().toLowerCase(Locale.ROOT));
        if (option.has("hint")) {
            for (String hint : option.get("hint").getAsString().split("[,;]")) {
                String word = hint.trim().toLowerCase(Locale.ROOT);
                // Some hints describe when to choose the option rather than naming it.
                if (!word.isEmpty() && !word.contains("nothing") && !word.equals("normal")) out.add(word);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public Map<String, Action> actions() {
        return actions;
    }

    public Set<String> options(String action, String param) {
        return actions.get(action).params().get(param).options();
    }
}
