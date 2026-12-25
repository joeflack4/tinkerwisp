package dev.tinkerwisp;

import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.Catalogue;
import dev.tinkerwisp.common.rules.Decision;
import dev.tinkerwisp.common.rules.RulesDecider;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RulesDeciderTest {
    private final RulesDecider rules = new RulesDecider(Catalogue.get());

    /** "action values..." for each call, joined with "+". */
    private static String calls(Decision decision) {
        return decision.calls().stream()
                .map(c -> c.action() + (c.params().isEmpty() ? "" : " " + String.join(" ", c.params().values())))
                .collect(Collectors.joining("+"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            build a small stone house          | build house small stone
            Build me a house, please!          | build house medium auto
            hey wisp can you build a tower     | build tower medium auto
            make a big stone tower             | build tower large stone
            I want a bridge                    | build bridge medium auto
            a huge sandy pyramid               | build pyramid huge sandstone
            build a very small log cabin       | build cabin tiny auto
            make me a little cottage           | build house small auto
            I would like a flower bed          | build garden medium auto
            build a snow house                 | build house medium snow
            build a giant glass fountain       | build fountain huge glass
            make a road                        | build path medium auto
            build a bonfire                    | build campfire medium auto
            build a castle wall                | build wall medium auto
            make a brick well                  | build well medium brick
            undo                               | undo
            take that back                     | undo
            remove what you just built         | undo
            I liked it better before           | undo
            make it day                        | set_time day
            make it night                      | set_time night
            turn it to sunset                  | set_time sunset
            midday                             | set_time noon
            make it rain                       | set_weather rain
            stop the rain                      | set_weather clear
            make it sunny                      | set_weather clear
            I want a thunderstorm              | set_weather thunder
            give me 64 torches                 | give_block torch 64
            give me some glass                 | give_block glass 16
            can I have a ladder                | give_block ladder 1
            I need a stack of oak logs         | give_block oak_log 64
            give me wood                       | give_block oak_planks 16
            flatten the ground                 | flatten medium
            make this area flat                | flatten medium
            flatten a big area                 | flatten large
            light it up                        | light_up medium
            it is too dark here                | light_up medium
            put torches around                 | light_up medium
            flatten the ground and build a house | flatten medium+build house medium auto
            build a small house and a tall tower | build house small auto+build tower medium auto
            """)
    void understandsRequests(String text, String expected) {
        Decision decision = rules.decide(text);
        assertEquals(Decision.Kind.ACT, decision.kind(), text);
        assertEquals(expected, calls(decision), text);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            hi                       | CHAT    | hello
            Hello there              | CHAT    | hello
            good morning             | CHAT    | hello
            what can you do          | CHAT    | help
            What can you build?      | CHAT    | help
            help                     | CHAT    | help
            thank you                | CHAT    | thanks
            do a backflip            | CLARIFY | clarify
            build a spaceship        | CLARIFY | clarify
            don't build a house      | CLARIFY | clarify
            where is my house        | CLARIFY | clarify
            destroy the tower        | CLARIFY | clarify
            tell me about night      | CLARIFY | clarify
            give me a diamond        | CLARIFY | clarify
            """)
    void chatsOrAsksAgain(String text, Decision.Kind kind, String key) {
        Decision decision = rules.decide(text);
        assertEquals(kind, decision.kind(), text + " " + calls(decision));
        assertEquals("tinkerwisp.rules." + key, decision.replyKey(), text);
        assertTrue(decision.calls().isEmpty());
    }
}
