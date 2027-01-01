package dev.openfeature.api;

/**
 * Lets a caller wait for the action that returned it, if it wants to.
 */
@FunctionalInterface
public interface Awaitable {

    /**
     * An already completed Awaitable. Awaiting this will return immediately.
     */
    Awaitable FINISHED = () -> {};

    /**
     * Blocks the calling thread until the action has completed. Returns immediately if it already has.
     */
    void await();
}
