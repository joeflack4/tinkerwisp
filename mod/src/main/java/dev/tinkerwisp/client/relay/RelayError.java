package dev.tinkerwisp.client.relay;

/** The relay's error codes, plus OFFLINE for when it cannot be reached at all. */
public enum RelayError {
    BAD_REQUEST, NOT_VERIFIED, FREE_USED_UP, SLOW_DOWN, BUDGET_SPENT, UNAVAILABLE, OFFLINE
}
