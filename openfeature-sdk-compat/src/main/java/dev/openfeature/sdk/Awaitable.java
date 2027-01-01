package dev.openfeature.sdk;

/**
 * A class to help with synchronization by allowing the optional awaiting of the associated action.
 *
 * @deprecated Use {@link dev.openfeature.api.Awaitable}.
 */
@Deprecated
public class Awaitable {

    /**
     * An already-completed Awaitable. Awaiting this will return immediately.
     */
    public static final Awaitable FINISHED = new Awaitable(true);

    private boolean isDone = false;

    public Awaitable() {}

    private Awaitable(boolean isDone) {
        this.isDone = isDone;
    }

    /**
     * Lets the calling thread wait until some other thread calls {@link Awaitable#wakeup()}. If
     * {@link Awaitable#wakeup()} has been called before the current thread invokes this method, it will return
     * immediately.
     */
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
     * Wakes up all threads that have called {@link Awaitable#await()} and lets them proceed.
     */
    public synchronized void wakeup() {
        isDone = true;
        this.notifyAll();
    }

    /**
     * Returns the 1.x view of something the 2.0 engine is doing.
     */
    static Awaitable of(dev.openfeature.api.Awaitable awaitable) {
        if (awaitable == dev.openfeature.api.Awaitable.FINISHED) {
            return FINISHED;
        }
        return new Awaitable() {
            @Override
            @SuppressWarnings("java:S3551") // the monitor of the 1.x class is not used
            public void await() {
                awaitable.await();
            }
        };
    }
}
