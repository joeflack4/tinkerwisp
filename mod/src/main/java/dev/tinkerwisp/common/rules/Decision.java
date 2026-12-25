package dev.tinkerwisp.common.rules;

import dev.tinkerwisp.common.catalogue.Call;

import java.util.List;

/** @param replyKey what to say for chat and clarify; null for act */
public record Decision(Kind kind, List<Call> calls, String replyKey) {
    public enum Kind { ACT, CHAT, CLARIFY }

    static Decision act(List<Call> calls) {
        return new Decision(Kind.ACT, List.copyOf(calls), null);
    }

    static Decision chat(String what) {
        return new Decision(Kind.CHAT, List.of(), "tinkerwisp.rules." + what);
    }

    static Decision clarify() {
        return new Decision(Kind.CLARIFY, List.of(), "tinkerwisp.rules.clarify");
    }
}
