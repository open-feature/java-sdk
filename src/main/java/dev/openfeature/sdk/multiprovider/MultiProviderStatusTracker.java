package dev.openfeature.sdk.multiprovider;

import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.EventProvider;
import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.ProviderEvent;
import dev.openfeature.sdk.ProviderEventDetails;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Tracks child lifecycle events and the aggregate multi-provider status. */
final class MultiProviderStatusTracker {
    private static final List<ProviderState> STATUS_PRECEDENCE = List.of(
            ProviderState.FATAL,
            ProviderState.NOT_READY,
            ProviderState.ERROR,
            ProviderState.STALE,
            ProviderState.READY);

    private final Map<FeatureProvider, ProviderState> states = new IdentityHashMap<>();
    private final Map<FeatureProvider, ProviderEventDetails> details = new IdentityHashMap<>();
    private final Map<EventProvider, BiConsumer<ProviderEvent, ProviderEventDetails>> observers =
            new IdentityHashMap<>();
    private final BiConsumer<ProviderEvent, ProviderEventDetails> emitter;
    private final BiConsumer<ProviderEvent, ProviderEventDetails> initializationEmitter;
    private boolean initialized;
    private boolean closed;

    MultiProviderStatusTracker(
            BiConsumer<ProviderEvent, ProviderEventDetails> emitter,
            BiConsumer<ProviderEvent, ProviderEventDetails> initializationEmitter) {
        this.emitter = emitter;
        this.initializationEmitter = initializationEmitter;
    }

    /** Attach children before starting any of their initialization tasks. */
    synchronized void attach(List<FeatureProvider> providers) {
        for (FeatureProvider provider : providers) {
            if (states.containsKey(provider)) {
                continue;
            }
            if (provider instanceof EventProvider) {
                EventProvider child = (EventProvider) provider;
                BiConsumer<ProviderEvent, ProviderEventDetails> observer =
                        (event, eventDetails) -> onEvent(child, event, eventDetails);
                child.addEventObserver(observer);
                observers.put(child, observer);
            }
            states.put(provider, ProviderState.NOT_READY);
        }
        initialized = false;
    }

    /** Initialize a child, tracking its result without shutting down recovering providers. */
    void initialize(FeatureProvider provider, EvaluationContext context, String domain) throws Exception {
        try {
            provider.initialize(context, domain);
            synchronized (this) {
                // An event emitted during initialization may already have marked the child stale
                // or in error. Successful initialization must not overwrite that newer status.
                if (states.get(provider) == ProviderState.NOT_READY) {
                    update(provider, ProviderState.READY, null);
                }
            }
        } catch (Exception error) {
            ErrorCode code =
                    error instanceof OpenFeatureError ? ((OpenFeatureError) error).getErrorCode() : ErrorCode.GENERAL;
            update(
                    provider,
                    code == ErrorCode.PROVIDER_FATAL ? ProviderState.FATAL : ProviderState.ERROR,
                    ProviderEventDetails.builder()
                            .errorCode(code)
                            .message(error.getMessage())
                            .build());
            throw error;
        }
    }

    /** Enable runtime status notifications after all child initialization tasks complete. */
    synchronized ProviderState initialized() {
        ProviderState state = aggregateState();
        ProviderEventDetails initialDetails = null;
        for (Map.Entry<FeatureProvider, ProviderState> entry : states.entrySet()) {
            if (entry.getValue() == state && details.get(entry.getKey()) != null) {
                initialDetails = details.get(entry.getKey());
                break;
            }
        }
        // Commit SDK state and queue its notification before a child can publish a recovery.
        emitStatus(state, initialDetails, initializationEmitter);
        initialized = true;
        return state;
    }

    private synchronized void onEvent(
            FeatureProvider provider, ProviderEvent event, ProviderEventDetails eventDetails) {
        if (closed) {
            return;
        }
        switch (event) {
            case PROVIDER_CONFIGURATION_CHANGED:
                emitter.accept(
                        event,
                        eventDetails == null ? ProviderEventDetails.builder().build() : eventDetails);
                break;
            case PROVIDER_READY:
                update(provider, ProviderState.READY, eventDetails);
                break;
            case PROVIDER_STALE:
                update(provider, ProviderState.STALE, eventDetails);
                break;
            case PROVIDER_ERROR:
                update(
                        provider,
                        eventDetails != null && eventDetails.getErrorCode() == ErrorCode.PROVIDER_FATAL
                                ? ProviderState.FATAL
                                : ProviderState.ERROR,
                        eventDetails);
                break;
            default:
                break;
        }
    }

    private synchronized void update(FeatureProvider provider, ProviderState state, ProviderEventDetails eventDetails) {
        if (closed) {
            return;
        }
        ProviderState previous = aggregateState();
        states.put(provider, state);
        details.put(provider, eventDetails);
        ProviderState aggregate = aggregateState();
        if (!initialized || aggregate == previous) {
            return;
        }
        emitStatus(aggregate, eventDetails, emitter);
    }

    private void emitStatus(
            ProviderState aggregate,
            ProviderEventDetails eventDetails,
            BiConsumer<ProviderEvent, ProviderEventDetails> target) {
        ProviderEventDetails forwarded =
                eventDetails == null ? ProviderEventDetails.builder().build() : eventDetails;
        switch (aggregate) {
            case READY:
                target.accept(ProviderEvent.PROVIDER_READY, forwarded);
                break;
            case STALE:
                target.accept(ProviderEvent.PROVIDER_STALE, forwarded);
                break;
            case FATAL:
            case ERROR:
                // A READY event can uncover another child's error. Its error code must describe
                // the aggregate status, particularly when recovering from FATAL to ERROR.
                ErrorCode code = aggregate == ProviderState.FATAL ? ErrorCode.PROVIDER_FATAL : ErrorCode.GENERAL;
                for (Map.Entry<FeatureProvider, ProviderState> entry : states.entrySet()) {
                    ProviderEventDetails childDetails = details.get(entry.getKey());
                    if (entry.getValue() == aggregate && childDetails != null && childDetails.getErrorCode() != null) {
                        code = childDetails.getErrorCode();
                        break;
                    }
                }
                target.accept(
                        ProviderEvent.PROVIDER_ERROR,
                        forwarded.toBuilder().errorCode(code).build());
                break;
            default:
                break;
        }
    }

    private ProviderState aggregateState() {
        for (ProviderState state : STATUS_PRECEDENCE) {
            if (states.containsValue(state)) {
                return state;
            }
        }
        return ProviderState.READY;
    }

    /** Detach children and ignore events already queued before shutdown. */
    synchronized void detach() {
        closed = true;
        observers.forEach(EventProvider::removeEventObserver);
        observers.clear();
    }
}
