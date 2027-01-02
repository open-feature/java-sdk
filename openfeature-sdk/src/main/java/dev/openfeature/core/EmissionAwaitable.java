package dev.openfeature.core;

import dev.openfeature.api.Awaitable;
import java.util.concurrent.CountDownLatch;

/**
 * The {@link Awaitable} of an event the SDK has accepted but not processed yet.
 */
class EmissionAwaitable implements Awaitable {

    private final CountDownLatch done = new CountDownLatch(1);

    @Override
    @SuppressWarnings("java:S2142")
    public void await() {
        while (true) {
            try {
                done.await();
                return;
            } catch (InterruptedException ignored) {
                // ignored, do not propagate the interrupted state
            }
        }
    }

    /**
     * Wakes up all threads that have called {@link #await()} and lets them proceed.
     */
    void wakeup() {
        done.countDown();
    }
}
