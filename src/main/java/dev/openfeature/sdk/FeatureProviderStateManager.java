package dev.openfeature.sdk;

import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class FeatureProviderStateManager implements EventProviderListener {
    private final FeatureProvider delegate;
    private final AtomicBoolean isInitialized = new AtomicBoolean();
    private final AtomicReference<ProviderState> state = new AtomicReference<>(ProviderState.NOT_READY);

    // Guarded by this monitor, together with event-driven status transitions.
    private boolean initializationEventPending;

    public FeatureProviderStateManager(FeatureProvider delegate) {
        this.delegate = delegate;
        if (delegate instanceof EventProvider) {
            ((EventProvider) delegate).setEventProviderListener(this);
        }
    }

    public void initialize(EvaluationContext evaluationContext) throws Exception {
        initialize(evaluationContext, null);
    }

    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        if (isInitialized.getAndSet(true)) {
            return;
        }
        try {
            delegate.initialize(evaluationContext, domain);
            synchronized (this) {
                // An event may already have established a more recent status during initialization.
                if (isInitialized.get() && state.get() == ProviderState.NOT_READY) {
                    setState(ProviderState.READY);
                    initializationEventPending = true;
                }
            }
        } catch (OpenFeatureError openFeatureError) {
            if (ErrorCode.PROVIDER_FATAL.equals(openFeatureError.getErrorCode())) {
                setState(ProviderState.FATAL);
            } else {
                setState(ProviderState.ERROR);
            }
            isInitialized.set(false);
            throw openFeatureError;
        } catch (Exception e) {
            setState(ProviderState.ERROR);
            isInitialized.set(false);
            throw e;
        }
    }

    public void shutdown() {
        delegate.shutdown();
        synchronized (this) {
            initializationEventPending = false;
            setState(ProviderState.NOT_READY);
            isInitialized.set(false);
        }
    }

    /** Dispatch the automatic ready notification unless a provider event has superseded it. */
    synchronized void runInitializationHandler(Consumer<FeatureProvider> afterInit) {
        if (initializationEventPending) {
            initializationEventPending = false;
            afterInit.accept(delegate);
        }
    }

    @Override
    public synchronized void onEmit(ProviderEvent event, ProviderEventDetails details) {
        ProviderState eventState;
        if (ProviderEvent.PROVIDER_ERROR.equals(event)) {
            eventState = details != null && details.getErrorCode() == ErrorCode.PROVIDER_FATAL
                    ? ProviderState.FATAL
                    : ProviderState.ERROR;
        } else if (ProviderEvent.PROVIDER_STALE.equals(event)) {
            eventState = ProviderState.STALE;
        } else if (ProviderEvent.PROVIDER_READY.equals(event)) {
            eventState = ProviderState.READY;
        } else {
            return;
        }
        initializationEventPending = false;
        setState(eventState);
    }

    private void setState(ProviderState state) {
        ProviderState oldState = this.state.getAndSet(state);
        if (oldState != state) {
            String providerName;
            if (delegate.getMetadata() == null || delegate.getMetadata().getName() == null) {
                providerName = "unknown";
            } else {
                providerName = delegate.getMetadata().getName();
            }
            logProviderStateTransition(providerName, oldState, state);
        }
    }

    private void logProviderStateTransition(String providerName, ProviderState oldState, ProviderState newState) {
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
