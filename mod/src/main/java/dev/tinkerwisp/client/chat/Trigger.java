package dev.tinkerwisp.client.chat;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which chat messages are meant for Wisp. */
public final class Trigger {
    private static final Pattern ADDRESSED = Pattern.compile(
            "^\\s*(?:hey[\\s,]+)?wisp(?![\\w'\u2019])[\\s,:;!.?-]*(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private Trigger() {
    }

    /** What was said to Wisp, without its name; empty if the message is for everyone else. */
    public static Optional<String> addressed(String message) {
        Matcher m = ADDRESSED.matcher(message);
        return m.matches() ? Optional.of(m.group(1).trim()) : Optional.empty();
    }
}
