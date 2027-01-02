package dev.openfeature.core;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class FeatureProviderStateManager {
    /** How long a shutdown waits for a running initialization, before it is called to abort it. */
    private static final long ABORT_AFTER_MILLIS = 1000;

    private final FeatureProvider delegate;

    // serializes initialize and shutdown of the provider; events must not need it, initialize may wait for them
    private final ReentrantLock lifecycle = new ReentrantLock();
    private volatile boolean initializeCalled;
    private volatile boolean closed;
    private volatile boolean outcomeEmitted;
    private volatile Exception failure;
    private final AtomicReference<ProviderState> state = new AtomicReference<>(ProviderState.NOT_READY);

    public FeatureProviderStateManager(FeatureProvider delegate) {
        this.delegate = delegate;
    }

    public boolean initialize(EvaluationContext evaluationContext) throws Exception {
        return initialize(evaluationContext, null);
    }

    /**
     * Initializes the provider unless it has nothing to initialize or that was already attempted. Waits for an attempt
     * that is still running. The state comes from the events the provider emits, not from the end of this method.
     *
     * @return whether this call initialized the provider
     */
    public boolean initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        if (!(delegate instanceof EventProvider)) {
            return false;
        }
        lifecycle.lock();
        try {
            if (initializeCalled || closed) {
                return false;
            }
            initializeCalled = true;
            failure = null;
            try {
                ((EventProvider) delegate).initialize(evaluationContext, domain);
            } catch (Exception e) {
                failure = e;
                warnWithoutOutcome("threw an exception from", "PROVIDER_ERROR", "emitProviderError before it throws");
                throw e;
            }
            warnWithoutOutcome("returned from", "PROVIDER_READY", "emitProviderReady before it returns");
            return true;
        } finally {
            lifecycle.unlock();
        }
    }

    private void warnWithoutOutcome(String ending, String missingEvent, String remedy) {
        // without initializeCalled, a shutdown has ended the initialization
        if (initializeCalled && !outcomeEmitted) {
            log.warn(
                    "Provider {} {} initialize without emitting {}, so its state is {}. It has to call {}.",
                    ProviderNames.of(delegate),
                    ending,
                    missingEvent,
                    getState(),
                    remedy);
        }
    }

    /**
     * Shuts the provider down. Gives a running initialization some time to end, then calls shutdown anyway: a
     * provider whose initialization hangs may need the call to give up. No requirement of the spec asks for this, the
     * explanation below requirement 2.5.2 mentions it.
     */
    public void shutdown() {
        boolean locked = false;
        try {
            locked = lifecycle.tryLock(ABORT_AFTER_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            initializeCalled = false;
            outcomeEmitted = false;
            delegate.shutdown();
        } finally {
            setState(ProviderState.NOT_READY);
            if (locked) {
                lifecycle.unlock();
            }
        }
    }

    /**
     * Shuts the provider down for good: an initialization that has not started yet never will.
     */
    void close() {
        closed = true;
        shutdown();
    }

    /**
     * Returns whether the current thread is inside {@link #initialize} of this provider.
     */
    boolean isInitializingOnThisThread() {
        return lifecycle.isHeldByCurrentThread();
    }

    /**
     * Returns the exception of the failed initialization, or {@code null} if it did not fail or an event has reported
     * a usable state since.
     */
    Exception getFailure() {
        ProviderState current = state.get();
        return current == ProviderState.READY || current == ProviderState.STALE ? null : failure;
    }

    public void onEmit(ProviderEvent event, ProviderEventDetails details) {
        changeState(event, details).run();
    }

    /**
     * Changes the state to the one associated with the event. Calls no code of the provider.
     *
     * @return writes the log message about the change, which asks the provider for its name
     */
    Runnable changeState(ProviderEvent event, ProviderEventDetails details) {
        ProviderState newState = associatedState(event, details);
        if (newState == null || closed) {
            return () -> {};
        }
        if (event != ProviderEvent.PROVIDER_STALE) {
            outcomeEmitted = true;
        }
        ProviderState oldState = state.getAndSet(newState);
        return () -> logProviderStateTransition(oldState, newState);
    }

    boolean isClosed() {
        return closed;
    }

    private static ProviderState associatedState(ProviderEvent event, ProviderEventDetails details) {
        switch (event) {
            case PROVIDER_READY:
                return ProviderState.READY;
            case PROVIDER_STALE:
                return ProviderState.STALE;
            case PROVIDER_ERROR:
                return details != null && details.errorCode() == ErrorCode.PROVIDER_FATAL
                        ? ProviderState.FATAL
                        : ProviderState.ERROR;
            default:
                return null;
        }
    }

    private void setState(ProviderState state) {
        logProviderStateTransition(this.state.getAndSet(state), state);
    }

    private void logProviderStateTransition(ProviderState oldState, ProviderState newState) {
        if (oldState == newState) {
            return;
        }
        String providerName = ProviderNames.of(delegate);
        var logMessage = "Provider {} transitioned from state {} to state {}";
        if (ProviderState.FATAL.equals(newState) || ProviderState.ERROR.equals(newState)) {
            log.error(logMessage, providerName, oldState, newState);
        } else if (ProviderState.ERROR.equals(oldState) || ProviderState.FATAL.equals(oldState)) {
            log.info(logMessage, providerName, oldState, newState);
        } else {
            log.debug(logMessage, providerName, oldState, newState);
        }
    }

    public ProviderState getState() {
        return state.get();
    }

    FeatureProvider getProvider() {
        return delegate;
    }

    public boolean hasSameProvider(FeatureProvider featureProvider) {
        return this.delegate.equals(featureProvider);
    }
}
