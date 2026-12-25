package dev.tinkerwisp.common.catalogue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Accepts only what the catalogue lists, fills in defaults and rejects everything else. */
public final class CallValidator {
    private final Catalogue catalogue;

    public CallValidator(Catalogue catalogue) {
        this.catalogue = catalogue;
    }

    /** The call with every parameter filled in, or empty if anything about it is not in the catalogue. */
    public Optional<Call> validate(Call call) {
        if (call == null || call.action() == null) return Optional.empty();
        Catalogue.Action action = catalogue.actions().get(call.action());
        if (action == null || !action.params().keySet().containsAll(call.params().keySet())) return Optional.empty();
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Catalogue.Param> entry : action.params().entrySet()) {
            String value = call.params().containsKey(entry.getKey())
                    ? call.params().get(entry.getKey())
                    : entry.getValue().def();
            if (value == null || !entry.getValue().options().contains(value)) return Optional.empty();
            out.put(entry.getKey(), value);
        }
        return Optional.of(new Call(action.id(), out));
    }

    /** Reads "action key=value ..." as typed after /wisp do. Not yet validated. */
    public static Optional<Call> parse(String line) {
        String[] words = line.trim().split("\\s+");
        if (words[0].isEmpty()) return Optional.empty();
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 1; i < words.length; i++) {
            int eq = words[i].indexOf('=');
            if (eq <= 0 || params.put(words[i].substring(0, eq), words[i].substring(eq + 1)) != null) {
                return Optional.empty();
            }
        }
        return Optional.of(new Call(words[0], params));
    }
}
