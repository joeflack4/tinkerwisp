package dev.tinkerwisp.client.relay;

import java.util.concurrent.CompletableFuture;

public interface RelayApi {
    CompletableFuture<TurnOutcome> turn(String text, String summary, boolean canUndo);

    /** @return free actions left, or null if the relay did not say */
    CompletableFuture<Integer> result(String turnId, int done, int failed);
}
