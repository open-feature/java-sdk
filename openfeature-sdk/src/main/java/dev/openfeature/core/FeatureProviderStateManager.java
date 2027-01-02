package dev.openfeature.core;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.exceptions.OpenFeatureError;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class FeatureProviderStateManager {
    private final FeatureProvider delegate;
    private final AtomicBoolean isInitialized = new AtomicBoolean();
    private final AtomicReference<ProviderState> state = new AtomicReference<>(ProviderState.NOT_READY);

    public FeatureProviderStateManager(FeatureProvider delegate) {
        this.delegate = delegate;
    }

    public boolean initialize(EvaluationContext evaluationContext) throws Exception {
        return initialize(evaluationContext, null);
    }

    /**
     * Initializes the provider unless that was already attempted. A state set by an event in the meantime is kept if
     * the initialization ends normally.
     *
     * @return whether this call initialized the provider
     */
    public boolean initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        if (isInitialized.getAndSet(true)) {
            return false;
        }
        try {
            delegate.initialize(evaluationContext, domain);
        } catch (OpenFeatureError openFeatureError) {
            if (ErrorCode.PROVIDER_FATAL.equals(openFeatureError.getErrorCode())) {
                setState(ProviderState.FATAL);
            } else {
                setState(ProviderState.ERROR);
            }
            throw openFeatureError;
        } catch (Exception e) {
            setState(ProviderState.ERROR);
            throw e;
        }
        if (state.compareAndSet(ProviderState.NOT_READY, ProviderState.READY)) {
            logProviderStateTransition(ProviderState.NOT_READY, ProviderState.READY);
        }
        return true;
    }

    public void shutdown() {
        delegate.shutdown();
        setState(ProviderState.NOT_READY);
        isInitialized.set(false);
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
        String providerName;
        if (delegate.getMetadata() == null || delegate.getMetadata().name() == null) {
            providerName = "unknown";
        } else {
            providerName = delegate.getMetadata().name();
        }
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
