package dev.openfeature.api;

import dev.openfeature.api.spi.ProviderEventListener;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A provider that owns its state and reports it with events. The SDK derives the state from nothing else, except that
 * a provider is {@link ProviderState#NOT_READY} after its shutdown.
 *
 * <p>Providers that override {@link #initialize(EvaluationContext, String)} or
 * {@link #initialize(EvaluationContext)} have to emit
 * <ul>
 *   <li>{@link ProviderEvent#PROVIDER_READY} before the method returns, see
 *       {@link #emitProviderReady(ProviderEventDetails)}</li>
 *   <li>{@link ProviderEvent#PROVIDER_ERROR} before the method throws, with {@link ErrorCode#PROVIDER_FATAL} if the
 *       provider can't recover, see {@link #emitProviderError(ProviderEventDetails)}</li>
 * </ul>
 * A provider that emits neither stays {@link ProviderState#NOT_READY}, and its flags resolve to their default values.
 *
 * @see <a href="https://openfeature.dev/specification/sections/providers#28-provider-status">Spec 2.8</a>
 */
public abstract class EventProvider implements FeatureProvider {
    private final AtomicReference<ProviderEventListener> listener = new AtomicReference<>();

    /**
     * Called once, when the provider is registered. Providers override this method or
     * {@link #initialize(EvaluationContext, String)} if they have to start something before they can resolve flags,
     * and emit the outcome as described for this class. This implementation emits
     * {@link ProviderEvent#PROVIDER_READY}, so call it last if you call it.
     *
     * <p>It is ok if the method is expensive.
     *
     * @param evaluationContext the API-level evaluation context at the time of initialization
     * @throws Exception if the initialization failed; the caller of
     *     {@link OpenFeatureAPI#setProviderAndWait(FeatureProvider)} gets it
     */
    public void initialize(EvaluationContext evaluationContext) throws Exception {
        emitProviderReady(ProviderEventDetails.builder().build());
    }

    /**
     * Like {@link #initialize(EvaluationContext)}, with the domain the provider is registered for. The SDK calls this
     * method, and this implementation calls the other one.
     *
     * <p>Providers that maintain per-domain state (for example a persistent cache) should override this
     * method and declare themselves {@linkplain #isDomainScoped() domain-scoped}.
     *
     * @param evaluationContext the API-level evaluation context at the time of initialization
     * @param domain            the bound domain, or {@code null} for the default provider
     * @throws Exception if the initialization failed
     */
    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        initialize(evaluationContext);
    }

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
            throw new IllegalStateException("Provider " + getMetadata().name() + " is already attached.");
        }
    }

    /**
     * Detaches the listener. Events emitted afterwards are dropped.
     */
    public final void detach() {
        listener.set(null);
    }

    /**
     * Emit the specified {@link ProviderEvent}. The state of the provider changes at once, event handlers run on
     * threads of the SDK.
     *
     * <p>This can be called from anywhere, including {@link #initialize(EvaluationContext)}. Each
     * handler gets the events in the order they are emitted. Between different handlers there is no order.
     *
     * @param event   The event type
     * @param details The details of the event
     * @return completes when the event is handed to the handlers. Waiting for it is safe in
     *     {@link #initialize(EvaluationContext)} too. {@link Awaitable#FINISHED} if the provider is not registered.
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
