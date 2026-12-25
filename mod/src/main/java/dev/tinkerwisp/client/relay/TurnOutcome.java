package dev.tinkerwisp.client.relay;

import dev.tinkerwisp.common.catalogue.Call;

import java.util.List;

/**
 * @param error      null if the turn worked
 * @param retryAfter seconds, with SLOW_DOWN
 * @param calls      only those the catalogue accepts
 * @param asked      how many calls the relay sent, so that dropped ones are reported as failed
 * @param remaining  free actions left, or null if unknown
 */
public record TurnOutcome(RelayError error, int retryAfter, String turnId, String kind, List<Call> calls,
                          int asked, String reply, Integer remaining) {
    public static TurnOutcome failed(RelayError error, int retryAfter) {
        return new TurnOutcome(error, retryAfter, null, null, List.of(), 0, null, null);
    }
}
