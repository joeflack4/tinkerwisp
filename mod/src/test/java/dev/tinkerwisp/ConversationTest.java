package dev.tinkerwisp;

import dev.tinkerwisp.client.chat.*;
import dev.tinkerwisp.client.relay.RelayApi;
import dev.tinkerwisp.client.relay.RelayError;
import dev.tinkerwisp.client.relay.TurnOutcome;
import dev.tinkerwisp.common.catalogue.Call;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class ConversationTest {
    /** A game, a server and a relay that only write down what happens. */
    private static final class Fake implements Conversation.Ui, Conversation.Server, Conversation.Settings, RelayApi {
        final List<String> seen = new ArrayList<>();
        final List<List<Call>> acts = new ArrayList<>();
        final List<WispOp> ops = new ArrayList<>();
        final List<String> turns = new ArrayList<>();
        final List<String> summaries = new ArrayList<>();
        final List<String> reports = new ArrayList<>();
        final Deque<CompletableFuture<TurnOutcome>> answers = new ArrayDeque<>();
        String requestId;
        boolean mod = true;
        Boolean online;
        long now = 1_000_000;
        final Conversation conversation =
                new Conversation(this, this, this, this, () -> "Daytime.", () -> now, Runnable::run);

        public void own(String text) { seen.add("own " + text); }
        public void say(String key, Object... args) { seen.add(key.replace("tinkerwisp.", "")); }
        public void reply(String text) { seen.add("reply " + text); }
        public void askConsent() { seen.add("ASK"); }
        public void hint(String key) { }
        public boolean hasMod() { return mod; }
        public void wisp(WispOp op) { ops.add(op); }
        public void act(String id, List<Call> calls) {
            requestId = id;
            acts.add(calls);
        }
        public Boolean online() { return online; }
        public boolean online(boolean value) {
            online = value;
            return true;
        }
        public CompletableFuture<TurnOutcome> turn(String text, String summary, boolean canUndo) {
            turns.add(text);
            summaries.add(summary + " " + canUndo);
            return answers.isEmpty() ? new CompletableFuture<>() : answers.poll();
        }
        public CompletableFuture<Integer> result(String turnId, int done, int failed) {
            reports.add(turnId + " " + done + " " + failed);
            return CompletableFuture.completedFuture(17);
        }

        void relaySays(String kind, String reply, int asked, Call... calls) {
            answers.add(CompletableFuture.completedFuture(
                    new TurnOutcome(null, 0, "t1", kind, List.of(calls), asked, reply, 19)));
        }

        void relayFails(RelayError error, int retryAfter) {
            answers.add(CompletableFuture.completedFuture(TurnOutcome.failed(error, retryAfter)));
        }

        void serverSays(boolean... ok) {
            List<Outcome> outcomes = new ArrayList<>();
            for (boolean worked : ok) {
                outcomes.add(worked ? new Outcome(true, "done", "tinkerwisp.result.done.build", List.of())
                        : new Outcome(false, "in_the_way", "tinkerwisp.result.in_the_way", List.of()));
            }
            conversation.results(requestId, outcomes);
        }

        boolean saw(String line) {
            return seen.contains(line);
        }

        long times(String line) {
            return seen.stream().filter(line::equals).count();
        }
    }

    private static final Call HOUSE =
            new Call("build", Map.of("structure", "house", "size", "small", "material", "auto"));

    @Test
    void asksOnceAndUsesTheRulesUntilAnswered() {
        Fake f = new Fake();
        f.conversation.chat("build a small house");
        assertEquals(1, f.times("ASK"));
        assertEquals("house", f.acts.getFirst().getFirst().param("structure"));
        assertEquals(List.of(WispOp.HELLO), f.ops);
        f.serverSays(true);
        assertTrue(f.saw("result.done.build"));
        f.conversation.chat("undo");
        assertEquals(1, f.times("ASK"));
        assertTrue(f.turns.isEmpty(), "nothing sent without a yes");
    }

    @Test
    void aNoKeepsEverythingAtHome() {
        Fake f = new Fake();
        f.conversation.command("online no");
        f.conversation.chat("tell me a story");
        assertTrue(f.turns.isEmpty());
        assertFalse(f.saw("ASK"));
        assertTrue(f.saw("rules.clarify"));
        f.conversation.command("online");
        assertTrue(f.saw("consent.is_off") && f.saw("ASK"));
    }

    @Test
    void privateDetailsGoNowhere() {
        Fake f = new Fake();
        f.online = true;
        f.conversation.chat("i am 9 and i live in Boston");
        f.conversation.command("my password is x");
        assertEquals(List.of("chat.private", "chat.private"), f.seen);
        assertTrue(f.turns.isEmpty() && f.acts.isEmpty() && f.ops.isEmpty());
    }

    @Test
    void relayReplyWhenAllWorkedAndTheCountsGoBack() {
        Fake f = new Fake();
        f.online = true;
        f.relaySays("act", "One small house coming up!", 1, HOUSE);
        f.conversation.chat("a house would be lovely");
        assertEquals(List.of("Daytime. Last build: none. false"), f.summaries);
        assertEquals(List.of(List.of(HOUSE)), f.acts);
        f.serverSays(true);
        assertTrue(f.saw("reply One small house coming up!"));
        assertEquals(List.of("t1 1 0"), f.reports);
        f.conversation.command("left");
        assertTrue(f.saw("chat.left"));
        f.conversation.chat("another");
        assertEquals("Daytime. Last build: small house. true", f.summaries.get(1));
    }

    @Test
    void failuresShowTheServersWordsAndAreReported() {
        Fake f = new Fake();
        f.online = true;
        f.relaySays("act", "Coming up!", 2, HOUSE);
        f.conversation.chat("build two things");
        f.serverSays(false);
        assertFalse(f.saw("reply Coming up!"));
        assertTrue(f.saw("result.in_the_way"));
        assertEquals(List.of("t1 0 2"), f.reports);
    }

    @Test
    void anActWithNothingUsablePromisesNothing() {
        Fake f = new Fake();
        f.online = true;
        f.relaySays("act", "Coming up!", 1);
        f.conversation.chat("build a volcano");
        assertTrue(f.acts.isEmpty());
        assertFalse(f.saw("reply Coming up!"));
        assertEquals(List.of("t1 0 1"), f.reports);
    }

    @Test
    void chatRepliesAreShownAsTheyAre() {
        Fake f = new Fake();
        f.online = true;
        f.relaySays("blocked", "Let's talk about building.", 0);
        f.conversation.chat("something else");
        assertTrue(f.saw("reply Let's talk about building."));
        assertTrue(f.reports.isEmpty());
    }

    @Test
    void oneRequestAtATime() {
        Fake f = new Fake();
        f.online = true;
        f.conversation.chat("first");
        f.conversation.chat("second");
        assertEquals(List.of("first"), f.turns);
        f.now += 41_000;
        f.conversation.chat("third");
        assertEquals(List.of("first", "third"), f.turns);
    }

    @Test
    void usedUpOrSpentStaysOffAndSaysSoOnce() {
        for (RelayError error : new RelayError[] {RelayError.FREE_USED_UP, RelayError.BUDGET_SPENT}) {
            Fake f = new Fake();
            f.online = true;
            f.relayFails(error, 0);
            f.conversation.chat("make it night");
            assertEquals("set_time", f.acts.getFirst().getFirst().action(), "the rules take over");
            f.serverSays(true);
            f.now += 24L * 3600 * 1000;
            f.conversation.reset();
            f.conversation.chat("make it day");
            assertEquals(1, f.turns.size());
            assertEquals(1, f.times("relay." + error.name().toLowerCase(Locale.ROOT)));
        }
    }

    @Test
    void unavailableAndOfflinePauseForFiveMinutes() {
        for (RelayError error : new RelayError[] {RelayError.UNAVAILABLE, RelayError.OFFLINE,
                RelayError.NOT_VERIFIED}) {
            Fake f = new Fake();
            f.online = true;
            f.relayFails(error, 0);
            f.conversation.chat("hello");
            f.now += 299_000;
            f.conversation.chat("hello");
            assertEquals(1, f.turns.size());
            assertEquals(1, f.times("relay." + error.name().toLowerCase(Locale.ROOT)));
            f.now += 2_000;
            f.conversation.chat("hello");
            assertEquals(2, f.turns.size());
        }
    }

    @Test
    void slowDownWaitsAsLongAsAskedAndBadRequestIsQuiet() {
        Fake f = new Fake();
        f.online = true;
        f.relayFails(RelayError.SLOW_DOWN, 30);
        f.conversation.chat("hello");
        f.now += 29_000;
        f.conversation.chat("hello");
        assertEquals(1, f.turns.size());
        f.now += 2_000;
        f.relayFails(RelayError.BAD_REQUEST, 0);
        f.conversation.chat("hello");
        f.conversation.chat("hello");
        assertEquals(3, f.turns.size());
        assertFalse(f.seen.contains("relay.bad_request"));
    }

    @Test
    void aWorldWithoutTheModIsToldOnce() {
        Fake f = new Fake();
        f.online = true;
        f.mod = false;
        f.conversation.chat("build a house");
        f.conversation.chat("build a house");
        f.conversation.command("come");
        assertEquals(1, f.times("chat.no_mod"));
        assertTrue(f.turns.isEmpty() && f.acts.isEmpty() && f.ops.isEmpty());
    }

    @Test
    void comeAndDismiss() {
        Fake f = new Fake();
        f.conversation.command("come");
        f.conversation.command("dismiss");
        assertEquals(List.of(WispOp.COME, WispOp.DISMISS), f.ops);
    }

    @Test
    void onlyMessagesToWispAreTaken() {
        assertEquals(Optional.of("build a house"), Trigger.addressed("wisp, build a house"));
        assertEquals(Optional.of("build a house"), Trigger.addressed("Hey Wisp build a house"));
        assertEquals(Optional.of("undo"), Trigger.addressed("WISP: undo"));
        assertEquals(Optional.of(""), Trigger.addressed("wisp"));
        for (String other : new String[] {"wisps are cool", "wisp's house", "I like wisp", "whisper", "hey all"}) {
            assertEquals(Optional.empty(), Trigger.addressed(other), other);
        }
    }
}
