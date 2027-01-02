package dev.openfeature.api.spi;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;

/**
 * Receives the events of an {@link EventProvider}. An SDK attaches one to every event provider it runs.
 */
@FunctionalInterface
public interface ProviderEventListener {

    /**
     * Called on the thread that emits the event, which may be inside
     * {@link dev.openfeature.api.FeatureProvider#initialize}. Implementations must not block, must run
     * event handlers on threads of their own, and must complete the result without waiting for the initialization.
     *
     * @param event   the event type
     * @param details the details of the event
     * @return completes when the event is handed to the handlers
     */
    Awaitable onEvent(ProviderEvent event, ProviderEventDetails details);
}
