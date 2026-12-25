package dev.tinkerwisp.client.chat;

import dev.tinkerwisp.client.relay.RelayApi;
import dev.tinkerwisp.client.relay.RelayError;
import dev.tinkerwisp.client.relay.TurnOutcome;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.Catalogue;
import dev.tinkerwisp.common.privacy.PrivacyFilter;
import dev.tinkerwisp.common.rules.Decision;
import dev.tinkerwisp.common.rules.RulesDecider;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;

/**
 * What happens between a player saying something and Wisp answering. No Minecraft classes, so it can
 * be tested alone. Used from the game's main thread only.
 */
public final class Conversation {
    /** Everything the player sees. */
    public interface Ui {
        void own(String text);

        /** A line from Wisp, from the language file. */
        void say(String key, Object... args);

        /** A line from Wisp, as written by the relay. */
        void reply(String text);

        /** The question before the first message is sent, with its two buttons. */
        void askConsent();

        /** A short hint above the hotbar. */
        void hint(String key);
    }

    public interface Server {
        boolean hasMod();

        void wisp(WispOp op);

        void act(String requestId, List<Call> calls);
    }

    public interface Settings {
        /** null until the player has answered. */
        Boolean online();

        boolean online(boolean value);
    }

    /** Longer than the slowest turn: four requests of eight seconds. */
    static final long STUCK_MILLIS = 40_000;
    static final long PAUSE_MILLIS = 5 * 60_000;

    private record Pending(String requestId, String turnId, String reply, int asked, List<Call> calls, long since) {
    }

    private final Ui ui;
    private final Server server;
    private final RelayApi relay;
    private final Settings settings;
    private final LongSupplier clock;
    private final Executor main;
    private final java.util.function.Supplier<String> place;
    private final RulesDecider rules = new RulesDecider(Catalogue.get());

    // Kept until the game closes.
    private long relayOffUntil;
    private Integer remaining;

    // Kept until the player leaves the world.
    private Pending pending;
    private int world;
    private boolean asked;
    private boolean warnedNoMod;
    private boolean canUndo;
    private String lastBuild;

    /**
     * @param relay null if there is no usable relay address
     * @param place fixed words about time and weather, for the relay
     */
    public Conversation(Ui ui, Server server, RelayApi relay, Settings settings,
                        java.util.function.Supplier<String> place, LongSupplier clock, Executor main) {
        this.ui = ui;
        this.server = server;
        this.relay = relay;
        this.settings = settings;
        this.place = place;
        this.clock = clock;
        this.main = main;
    }

    /** Joining or leaving a world. */
    public void reset() {
        world++;
        pending = null;
        asked = false;
        warnedNoMod = false;
        canUndo = false;
        lastBuild = null;
    }

    /** What followed /wisp. */
    public void command(String text) {
        String trimmed = text.trim();
        switch (trimmed.toLowerCase(Locale.ROOT)) {
            case "", "help" -> ui.say("tinkerwisp.chat.help");
            case "left" -> {
                if (remaining == null) ui.say("tinkerwisp.chat.left_unknown");
                else ui.say("tinkerwisp.chat.left", remaining);
            }
            case "online" -> {
                Boolean online = settings.online();
                ui.say(online == null ? "tinkerwisp.consent.unanswered"
                        : online ? "tinkerwisp.consent.is_on" : "tinkerwisp.consent.is_off");
                ui.askConsent();
            }
            case "online yes" -> answer(true);
            case "online no" -> answer(false);
            case "come" -> wisp(WispOp.COME, "tinkerwisp.chat.coming");
            case "dismiss" -> wisp(WispOp.DISMISS, "tinkerwisp.chat.bye");
            default -> chat(Trigger.addressed(trimmed).orElse(trimmed));
        }
    }

    private void answer(boolean yes) {
        asked = true;
        boolean saved = settings.online(yes);
        ui.say(yes ? "tinkerwisp.consent.yes" : "tinkerwisp.consent.no");
        if (!saved) ui.say("tinkerwisp.consent.not_saved");
    }

    private void wisp(WispOp op, String key) {
        if (!server.hasMod()) {
            noMod();
            return;
        }
        server.wisp(op);
        ui.say(key);
    }

    private void noMod() {
        if (!warnedNoMod) ui.say("tinkerwisp.chat.no_mod");
        else ui.hint("tinkerwisp.chat.no_mod_short");
        warnedNoMod = true;
    }

    /** Something said to Wisp, without its name. */
    public void chat(String text) {
        long now = clock.getAsLong();
        if (pending != null && now - pending.since < STUCK_MILLIS) {
            ui.hint("tinkerwisp.chat.busy");
            return;
        }
        pending = null;
        // Stopped before it is shown, so that it is not written into the game's log either.
        if (PrivacyFilter.isPrivate(text)) {
            ui.say("tinkerwisp.chat.private");
            return;
        }
        ui.own(text);
        if (!server.hasMod()) {
            noMod();
            return;
        }
        server.wisp(WispOp.HELLO);
        Boolean online = settings.online();
        if (online == null && !asked) {
            asked = true;
            ui.askConsent();
        }
        if (Boolean.TRUE.equals(online) && relay != null && !text.isBlank() && now >= relayOffUntil) {
            askRelay(text, now);
        } else {
            useRules(text);
        }
    }

    private void askRelay(String text, long now) {
        Pending waiting = new Pending(null, null, null, 0, List.of(), now);
        pending = waiting;
        int started = world;
        ui.hint("tinkerwisp.chat.thinking");
        String summary = place.get() + " Last build: " + (lastBuild == null ? "none" : lastBuild) + ".";
        relay.turn(text, summary, canUndo).whenCompleteAsync((outcome, error) -> {
            if (started != world || pending != waiting) return;
            pending = null;
            answered(text, error == null ? outcome : TurnOutcome.failed(RelayError.OFFLINE, 0));
        }, main);
    }

    private void answered(String text, TurnOutcome outcome) {
        long now = clock.getAsLong();
        if (outcome.error() != null) {
            switch (outcome.error()) {
                case FREE_USED_UP -> off(Long.MAX_VALUE, "tinkerwisp.relay.free_used_up");
                case BUDGET_SPENT -> off(Long.MAX_VALUE, "tinkerwisp.relay.budget_spent");
                case UNAVAILABLE -> off(now + PAUSE_MILLIS, "tinkerwisp.relay.unavailable");
                case OFFLINE -> off(now + PAUSE_MILLIS, "tinkerwisp.relay.offline");
                // Asking again at once would only use up the limit on passes.
                case NOT_VERIFIED -> off(now + PAUSE_MILLIS, "tinkerwisp.relay.not_verified");
                case SLOW_DOWN -> off(now + Math.clamp(outcome.retryAfter(), 0, 3600) * 1000L,
                        "tinkerwisp.relay.slow_down");
                case BAD_REQUEST -> {
                }
            }
            useRules(text);
            return;
        }
        if (outcome.remaining() != null) remaining = outcome.remaining();
        if (outcome.kind().equals("act") && !outcome.calls().isEmpty()) {
            send(outcome.turnId(), outcome.reply(), outcome.asked(), outcome.calls());
            return;
        }
        if (outcome.asked() > 0) report(outcome.turnId(), 0, outcome.asked());
        // An "act" with nothing usable in it must not promise anything.
        if (outcome.reply() != null && !outcome.kind().equals("act")) ui.reply(outcome.reply());
        else ui.say("tinkerwisp.rules.clarify");
    }

    private void off(long until, String key) {
        relayOffUntil = until;
        ui.say(key);
    }

    private void useRules(String text) {
        Decision decision = rules.decide(text);
        if (decision.kind() == Decision.Kind.ACT) send(null, null, 0, decision.calls());
        else ui.say(decision.replyKey());
    }

    private void send(String turnId, String reply, int count, List<Call> calls) {
        String requestId = UUID.randomUUID().toString();
        pending = new Pending(requestId, turnId, reply, count, calls, clock.getAsLong());
        server.act(requestId, calls);
    }

    private void report(String turnId, int done, int failed) {
        relay.result(turnId, done, failed).thenAcceptAsync(left -> {
            if (left != null) remaining = left;
        }, main);
    }

    /** The server's answer to an act. */
    public void results(String requestId, List<Outcome> outcomes) {
        if (pending == null || !requestId.equals(pending.requestId)) return;
        Pending done = pending;
        pending = null;
        int worked = 0;
        for (int i = 0; i < outcomes.size(); i++) {
            Outcome outcome = outcomes.get(i);
            if (outcome.code().equals("nothing_to_undo")) canUndo = false;
            if (!outcome.ok()) continue;
            worked++;
            if (i < done.calls.size()) remember(done.calls.get(i));
        }
        if (done.reply != null && !outcomes.isEmpty() && worked == outcomes.size()) {
            ui.reply(done.reply);
        } else {
            outcomes.forEach(o -> ui.say(o.key(), o.args().toArray()));
        }
        if (done.turnId != null) {
            int count = Math.max(done.asked, done.calls.size());
            report(done.turnId, Math.min(worked, count), Math.max(0, count - worked));
        }
    }

    private void remember(Call call) {
        switch (call.action()) {
            case "build" -> {
                lastBuild = call.param("size") + " " + call.param("structure");
                canUndo = true;
            }
            case "flatten", "light_up" -> canUndo = true;
            case "undo" -> lastBuild = null;
            default -> {
            }
        }
    }
}
