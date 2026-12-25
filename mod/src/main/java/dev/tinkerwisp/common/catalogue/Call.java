package dev.tinkerwisp.common.catalogue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** One thing to do: an action id from the catalogue and a value per parameter. */
public record Call(String action, Map<String, String> params) {
    public Call {
        params = params == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    public String param(String name) {
        return params.get(name);
    }
}
