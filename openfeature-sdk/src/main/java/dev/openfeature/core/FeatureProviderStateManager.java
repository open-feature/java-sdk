package dev.openfeature.core;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.exceptions.OpenFeatureError;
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
    private volatile Exception failure;
    private final AtomicReference<ProviderState> state = new AtomicReference<>(ProviderState.NOT_READY);

    public FeatureProviderStateManager(FeatureProvider delegate) {
        this.delegate = delegate;
    }

    public boolean initialize(EvaluationContext evaluationContext) throws Exception {
        return initialize(evaluationContext, null);
    }

    /**
     * Initializes the provider unless that was already attempted. Waits for an attempt that is still running. A state
     * set by an event in the meantime is kept if the initialization ends normally.
     *
     * @return whether this call initialized the provider
     */
    public boolean initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        lifecycle.lock();
        try {
            if (initializeCalled || closed) {
                return false;
            }
            initializeCalled = true;
            failure = null;
            try {
                delegate.initialize(evaluationContext, domain);
            } catch (Exception e) {
                failure = e;
                if (!initializeCalled) {
                    // shut down in the meantime, the state stays NOT_READY
                    throw e;
                }
                boolean fatal = e instanceof OpenFeatureError
                        && ErrorCode.PROVIDER_FATAL.equals(((OpenFeatureError) e).getErrorCode());
                setState(fatal ? ProviderState.FATAL : ProviderState.ERROR);
                throw e;
            }
            if (!initializeCalled) {
                // shut down in the meantime, the state stays NOT_READY
                return false;
            }
            if (state.compareAndSet(ProviderState.NOT_READY, ProviderState.READY)) {
                logProviderStateTransition(ProviderState.NOT_READY, ProviderState.READY);
            }
            return true;
        } finally {
            lifecycle.unlock();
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
     * a better state since.
     */
    Exception getFailure() {
        ProviderState current = state.get();
        return current == ProviderState.ERROR || current == ProviderState.FATAL ? failure : null;
    }

    public void onEmit(ProviderEvent event, ProviderEventDetails details) {
        if (ProviderEvent.PROVIDER_ERROR.equals(event)) {
            if (details != null && details.errorCode() == ErrorCode.PROVIDER_FATAL) {
                setState(ProviderState.FATAL);
            } else {
                setState(ProviderState.ERROR);
            }
        } else if (ProviderEvent.PROVIDER_STALE.equals(event)) {
            setState(ProviderState.STALE);
        } else if (ProviderEvent.PROVIDER_READY.equals(event)) {
            setState(ProviderState.READY);
        }
    }

    private void setState(ProviderState state) {
        ProviderState oldState = this.state.getAndSet(state);
        if (oldState != state) {
            logProviderStateTransition(oldState, state);
        }
    }

    private void logProviderStateTransition(ProviderState oldState, ProviderState newState) {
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
