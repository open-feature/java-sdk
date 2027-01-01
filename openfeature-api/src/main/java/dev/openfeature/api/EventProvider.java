package dev.openfeature.api;

import dev.openfeature.api.spi.ProviderEventListener;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Abstract EventProvider. Providers must extend this class to support events.
 * Emit events with {@link #emit(ProviderEvent, ProviderEventDetails)}. Please
 * note that the SDK will automatically emit
 * {@link ProviderEvent#PROVIDER_READY } or
 * {@link ProviderEvent#PROVIDER_ERROR } accordingly when
 * {@link FeatureProvider#initialize(EvaluationContext)} completes successfully
 * or with error, so these events need not be emitted manually during
 * initialization.
 *
 * @see FeatureProvider
 */
public abstract class EventProvider implements FeatureProvider {
    private final AtomicReference<ProviderEventListener> listener = new AtomicReference<>();

    /**
     * Attaches the listener that receives the events of this provider. Called by the SDK that runs this
     * provider, not by applications or by the provider itself.
     *
     * @param listener receives all events emitted from now on
     * @throws IllegalStateException if another listener is attached
     */
    public final void attach(ProviderEventListener listener) {
        Objects.requireNonNull(listener, "listener");
        if (!this.listener.compareAndSet(null, listener)) {
            throw new IllegalStateException("Provider " + getMetadata().getName() + " is already attached.");
        }
    }

    /**
     * Detaches the listener. Events emitted afterwards are dropped.
     */
    public final void detach() {
        listener.set(null);
    }

    /**
     * Emit the specified {@link ProviderEvent}. Never blocks, so it can be called from anywhere, including
     * {@link #initialize(EvaluationContext)}.
     *
     * @param event   The event type
     * @param details The details of the event
     * @return completes when the SDK has processed the event. Don't wait for it in
     *     {@link #initialize(EvaluationContext)}: events are processed after the initialization.
     */
    public Awaitable emit(ProviderEvent event, ProviderEventDetails details) {
        ProviderEventListener current = listener.get();
        return current == null ? Awaitable.FINISHED : current.onEvent(event, details);
    }

    /**
     * Emit a {@link ProviderEvent#PROVIDER_READY} event.
     * Shorthand for {@link #emit(ProviderEvent, ProviderEventDetails)}
     *
     * @param details The details of the event
     */
    public Awaitable emitProviderReady(ProviderEventDetails details) {
        return emit(ProviderEvent.PROVIDER_READY, details);
    }

    /**
     * Emit a
     * {@link ProviderEvent#PROVIDER_CONFIGURATION_CHANGED}
     * event. Shorthand for {@link #emit(ProviderEvent, ProviderEventDetails)}
     *
     * @param details The details of the event
     */
    public Awaitable emitProviderConfigurationChanged(ProviderEventDetails details) {
        return emit(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, details);
    }

    /**
     * Emit a {@link ProviderEvent#PROVIDER_STALE} event.
     * Shorthand for {@link #emit(ProviderEvent, ProviderEventDetails)}
     *
     * @param details The details of the event
     */
    public Awaitable emitProviderStale(ProviderEventDetails details) {
        return emit(ProviderEvent.PROVIDER_STALE, details);
    }

    /**
     * Emit a {@link ProviderEvent#PROVIDER_ERROR} event.
     * Shorthand for {@link #emit(ProviderEvent, ProviderEventDetails)}
     *
     * @param details The details of the event
     */
    public Awaitable emitProviderError(ProviderEventDetails details) {
        return emit(ProviderEvent.PROVIDER_ERROR, details);
    }
}
