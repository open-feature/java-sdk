package dev.openfeature.core;

import dev.openfeature.api.Awaitable;

/**
 * The {@link Awaitable} of an event the SDK has accepted but not processed yet.
 */
class EmissionAwaitable implements Awaitable {

    private boolean isDone = false;

    @Override
    @SuppressWarnings("java:S2142")
    public synchronized void await() {
        while (!isDone) {
            try {
                this.wait();
            } catch (InterruptedException ignored) {
                // ignored, do not propagate the interrupted state
            }
        }
    }

    /**
     * Wakes up all threads that have called {@link #await()} and lets them proceed.
     */
    synchronized void wakeup() {
        isDone = true;
        this.notifyAll();
    }
}
