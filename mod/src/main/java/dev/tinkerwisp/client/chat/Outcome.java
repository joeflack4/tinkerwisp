package dev.tinkerwisp.client.chat;

import java.util.List;

/** How one call went, as the server reported it. */
public record Outcome(boolean ok, String code, String key, List<String> args) {
}
