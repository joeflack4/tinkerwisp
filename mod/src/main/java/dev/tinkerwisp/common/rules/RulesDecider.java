package dev.tinkerwisp.common.rules;

import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.catalogue.Catalogue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Understands plain requests without any network, using the catalogue's labels, hints and examples. */
public final class RulesDecider {
    private static final Pattern GREETING = Pattern.compile(
            "(hi|hello|hey|yo|howdy|hiya|good (morning|afternoon|evening))( there)?( wisp)?");
    private static final Pattern HELP = Pattern.compile(
            "\\bwhat (can|do) you (do|build|make)\\b|^help( me)?$|\\bhow (does this|do you) work\\b");
    private static final Pattern THANKS = Pattern.compile("(thanks|thank you|thx)( so much)?( wisp)?");
    private static final Pattern REFUSAL = Pattern.compile("^(dont|do not|never)\\b");
    private static final Pattern UNDO = Pattern.compile(
            "\\bundo\\b|\\btake (it|that|this) back\\b|\\bput it back\\b|\\bi liked it better before\\b"
            + "|\\b(remove|delete|get rid of) (it|that|what you)\\b");
    private static final Pattern LIGHT = Pattern.compile(
            "\\blight\\b.*\\bup\\b|\\b(too|so|very) dark\\b|\\btorches (around|here)\\b"
            + "|\\b(put|place|add) (some |down |up )*torch(es)?\\b|\\bneed (some )?light\\b");
    private static final Pattern GIVE = Pattern.compile(
            "\\b(give me|hand me|get me|can i (have|get)|could i (have|get)|may i have|i need|i want|i would like|id like)\\b");
    private static final Pattern BUILD = Pattern.compile(
            "\\b(build|make|create|construct|put|give me|can i (have|get)|i need|i want|i would like|id like)\\b");
    private static final Pattern NOT_BUILD = Pattern.compile("\\b(remove|delete|destroy|break|where|go|take me)\\b");
    private static final Pattern ASKS_CHANGE = Pattern.compile(
            "\\b(make|turn|set|change|start|let|i want|can it be|time|weather|please be)\\b");
    private static final Pattern STOP_WEATHER = Pattern.compile(
            "\\b(stop|no more|end) (the )?(rain|raining|storm|thunder|snow|snowing|thunderstorm)\\b|\\bclear (the )?(weather|sky|skies)\\b");
    private static final Pattern FLATTEN = Pattern.compile(
            "\\bflatten\\b|\\b(make|get)\\b.*\\bflat\\b|\\blevel (the|this|my) (ground|area|land|floor)\\b");

    private final Catalogue catalogue;
    private final CallValidator validator;

    public RulesDecider(Catalogue catalogue) {
        this.catalogue = catalogue;
        this.validator = new CallValidator(catalogue);
    }

    public Decision decide(String text) {
        String s = normalize(text);
        if (s.isEmpty() || GREETING.matcher(s).matches()) return Decision.chat("hello");
        if (HELP.matcher(s).find()) return Decision.chat("help");
        if (THANKS.matcher(s).matches()) return Decision.chat("thanks");
        if (REFUSAL.matcher(s).find()) return Decision.clarify();

        // Two things in one go: only if each half is understood by itself.
        String[] parts = s.split(" and then | then | and ");
        if (parts.length == 2) {
            Optional<Call> first = one(parts[0]);
            Optional<Call> second = one(parts[1]);
            if (first.isPresent() && second.isPresent()) return Decision.act(List.of(first.get(), second.get()));
        }
        return one(s).map(call -> Decision.act(List.of(call))).orElseGet(Decision::clarify);
    }

    static String normalize(String text) {
        String s = text.toLowerCase(Locale.ROOT).replace("'", "").replace("\u2019", "")
                .replaceAll("[^a-z0-9 -]", " ").replaceAll("\\s+", " ").trim();
        s = s.replaceFirst("^(hey )?wisp( |$)", "").trim();
        String before;
        do {
            before = s;
            s = s.replaceFirst("^(please|can you|could you|will you|would you|now|ok|okay) ", "")
                    .replaceFirst(" (please|wisp|for me|now)$", "").trim();
        } while (!s.equals(before));
        return s;
    }

    private Optional<Call> one(String s) {
        if (UNDO.matcher(s).find()) return call("undo", Map.of());

        Match structure = find(s, "build", "structure", Map.of());
        boolean gives = GIVE.matcher(s).find();
        Match block = find(s, "give_block", "block", Map.of("wood", "oak_planks", "wooden planks", "oak_planks"));
        if (gives && block != null && structure == null) return give(s, block);

        if (structure == null) {
            if (LIGHT.matcher(s).find()) return call("light_up", sized(s));
            if (FLATTEN.matcher(s).find()) return call("flatten", sized(s));
            Optional<Call> sky = weather(s);
            if (sky.isPresent()) return sky;
            return time(s);
        }
        if (NOT_BUILD.matcher(s).find()) return Optional.empty();

        // The structure's own words must not be read again as a material ("log cabin").
        String rest = s.replaceFirst("\\b" + Pattern.quote(structure.word) + "s?\\b", " ");
        Match size = find(rest, "build", "size", Map.of("very small", "tiny", "very big", "huge", "very large", "huge",
                "cozy", "small", "little", "small"));
        Match material = find(rest, "build", "material", Map.of("wooden", "wood", "snowy", "snow", "bricks", "brick"));
        if (!BUILD.matcher(s).find() && !bare(rest, size, material)) return Optional.empty();
        Map<String, String> params = new LinkedHashMap<>();
        params.put("structure", structure.option);
        if (size != null) params.put("size", size.option);
        if (material != null) params.put("material", material.option);
        return call("build", params);
    }

    /** Whether nothing is left but the size, the material and small words: "a big stone tower". */
    private static boolean bare(String rest, Match size, Match material) {
        String left = rest;
        for (Match m : new Match[] {size, material}) {
            if (m != null) left = left.replaceFirst("\\b" + Pattern.quote(m.word) + "\\b", " ");
        }
        return left.replaceAll("\\b(a|an|the|one|some|really|very|here|there|tall|nice|cool|new)\\b", " ").isBlank();
    }

    private Optional<Call> give(String s, Match block) {
        String amount = null;
        Matcher number = Pattern.compile("\\b(\\d+)\\b").matcher(s);
        if (number.find()) {
            String digits = number.group(1);
            int n = digits.length() > 6 ? Integer.MAX_VALUE : Integer.parseInt(digits);
            amount = n <= 1 ? "1" : n <= 16 ? "16" : "64";
        } else if (s.matches(".*\\b(a stack|lots|many|a lot)\\b.*")) {
            amount = "64";
        } else if (s.matches(".*\\b(some|a few)\\b.*")) {
            amount = "16";
        } else if (s.matches(".*\\b(a|an|one|a single)\\b.*")) {
            amount = "1";
        }
        Map<String, String> params = new LinkedHashMap<>();
        params.put("block", block.option);
        if (amount != null) params.put("amount", amount);
        return call("give_block", params);
    }

    private Map<String, String> sized(String s) {
        if (s.matches(".*\\b(small|little|tiny|mini)\\b.*")) return Map.of("size", "small");
        if (s.matches(".*\\b(large|big|huge|giant|enormous|massive)\\b.*")) return Map.of("size", "large");
        return Map.of();
    }

    private Optional<Call> weather(String s) {
        if (STOP_WEATHER.matcher(s).find()) return call("set_weather", Map.of("weather", "clear"));
        Match match = find(s, "set_weather", "weather", Map.of("snowy", "rain", "rainy", "rain"));
        if (match == null || !asked(s, match)) return Optional.empty();
        return call("set_weather", Map.of("weather", match.option));
    }

    private Optional<Call> time(String s) {
        Match match = find(s, "set_time", "time", Map.of("nighttime", "night", "night time", "night"));
        if (match == null || !asked(s, match)) return Optional.empty();
        return call("set_time", Map.of("time", match.option));
    }

    /** A weather or time word counts when a change is asked for, or when it is nearly all that was said. */
    private static boolean asked(String s, Match match) {
        if (ASKS_CHANGE.matcher(s).find()) return true;
        return s.replaceFirst("\\b" + Pattern.quote(match.word) + "s?\\b", " ")
                .replaceAll("\\b(a|the|it|be|is|time|sunny)\\b", " ").isBlank();
    }

    private record Match(String option, String word) {
    }

    /** The longest of an option's words that appears, plural or not. Later options win a shared word. */
    private Match find(String s, String action, String param, Map<String, String> extra) {
        Map<String, String> words = new LinkedHashMap<>();
        catalogue.actions().get(action).params().get(param).words().forEach((option, list) -> {
            if (!option.equals("auto")) list.forEach(word -> words.put(word, option));
        });
        words.putAll(extra);
        Match best = null;
        for (Map.Entry<String, String> entry : words.entrySet()) {
            String word = entry.getKey();
            if (word.equals("a") || (best != null && best.word.length() >= word.length())) continue;
            if (Pattern.compile("\\b" + Pattern.quote(word) + "s?\\b").matcher(s).find()) {
                best = new Match(entry.getValue(), word);
            }
        }
        return best;
    }

    private Optional<Call> call(String action, Map<String, String> params) {
        return validator.validate(new Call(action, params));
    }
}
