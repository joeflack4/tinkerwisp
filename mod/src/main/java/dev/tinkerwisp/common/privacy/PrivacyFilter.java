package dev.tinkerwisp.common.privacy;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Spots private details before anything leaves the computer. It errs on the side of stopping; it cannot
 * catch everything.
 */
public final class PrivacyFilter {
    private static final String AGE_WORDS =
            "(\\d{1,2}|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen)";
    /** Words that show a number is about building, not about a home address. */
    private static final String NOT_STREET_NAME =
            "(?!(wide|long|big|tall|high|deep|block|blocks|torch|torches|the|a|an|this|that|of|in|by|and|to|more|"
            + "small|huge|large|tiny|medium|stone|brick|wood|wooden|glass|sand|snow)\\b)";

    private static final List<Pattern> PATTERNS = List.of(
            // Email, written plainly or spelled out.
            Pattern.compile("[a-z0-9._%+-]+\\s*@\\s*[a-z0-9-]+(\\.[a-z0-9-]+)+"),
            Pattern.compile("\\b\\S+ at \\S+ dot (com|net|org|edu|co|uk)\\b"),
            // Seven or more digits, however they are spaced.
            Pattern.compile("(\\d[\\s().+-]{0,2}){6,}\\d"),
            Pattern.compile("\\b\\d{1,5}\\s+(" + NOT_STREET_NAME + "[a-z]+\\s+){1,3}"
                    + "(street|st|avenue|ave|road|rd|lane|ln|drive|dr|court|ct|boulevard|blvd|way|place|terrace|crescent|close)\\b"),
            Pattern.compile("\\bmy name is\\s+[a-z'-]+\\s+(?!(and|can|could|please|i|build|make|give|what|the|a)\\b)[a-z'-]+"),
            Pattern.compile("\\bi (live|am living)\\b|\\bim living\\b|\\bmy (home )?address\\b"),
            Pattern.compile("\\bmy (pass ?word|school|phone( number)?|email)\\b|\\bpassword is\\b|\\bi go to \\S+( \\S+)? school\\b"),
            Pattern.compile("\\b(i am|im)\\s+" + AGE_WORDS
                    + "\\b(?!\\s*(blocks?|steps?|away|meters?|metres?|of)\\b)"),
            Pattern.compile("\\b" + AGE_WORDS + "\\s+years?\\s+old\\b|\\bmy age is\\b"));

    private PrivacyFilter() {
    }

    public static boolean isPrivate(String text) {
        String s = text.toLowerCase(Locale.ROOT).replace("'", "").replace("\u2019", "").replaceAll("\\s+", " ");
        return PATTERNS.stream().anyMatch(p -> p.matcher(s).find());
    }
}
