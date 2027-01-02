package dev.openfeature.core;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.EventDetails;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.core.internal.ConfigurableThreadFactory;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * Util class for storing and running handlers.
 */
@Slf4j
class EventSupport {

    public static final int SHUTDOWN_TIMEOUT_SECONDS = 3;

    // we use a v4 uuid as a "placeholder" for anonymous clients, since
    // ConcurrentHashMap doesn't support nulls
    private static final String DEFAULT_CLIENT_UUID = UUID.randomUUID().toString();
    private final Map<String, HandlerStore> handlerStores = new ConcurrentHashMap<>();
    private final HandlerStore globalHandlerStore = new HandlerStore();
    private final ExecutorService emitterExecutor =
            Executors.newCachedThreadPool(new ConfigurableThreadFactory("openfeature-event-emitter-thread", true));
    private final ExecutorService taskExecutor =
            Executors.newCachedThreadPool(new ConfigurableThreadFactory("openfeature-event-handler-thread", true));

    /**
     * Run all the event handlers associated with this domain.
     * If the domain is null, handlers attached to unnamed clients will run.
     *
     * @param domain       the domain to run event handlers for, or null
     * @param event        the event type
     * @param eventDetails the event details
     */
    public void runClientHandlers(String domain, ProviderEvent event, EventDetails eventDetails) {
        domain = Optional.ofNullable(domain).orElse(DEFAULT_CLIENT_UUID);

        // run handlers if they exist
        Optional.ofNullable(handlerStores.get(domain))
                .map(store -> store.handlerMap.get(event))
                .ifPresent(handlers -> handlers.forEach(handler -> runHandler(handler, eventDetails)));
    }

    /**
     * Run all the API (global) event handlers.
     *
     * @param event        the event type
     * @param eventDetails the event details
     */
    public void runGlobalHandlers(ProviderEvent event, EventDetails eventDetails) {
        globalHandlerStore.handlerMap.get(event).forEach(handler -> {
            runHandler(handler, eventDetails);
        });
    }

    /**
     * Add a handler for the specified domain, or all unnamed clients.
     *
     * @param domain  the domain to add handlers for, or else unnamed
     * @param event   the event type
     * @param handler the handler function to run
     */
    public void addClientHandler(String domain, ProviderEvent event, Consumer<EventDetails> handler) {
        final String name = Optional.ofNullable(domain).orElse(DEFAULT_CLIENT_UUID);

        // lazily create and cache a HandlerStore if it doesn't exist
        HandlerStore store = Optional.ofNullable(this.handlerStores.get(name)).orElseGet(() -> {
            HandlerStore newStore = new HandlerStore();
            this.handlerStores.put(name, newStore);
            return newStore;
        });
        store.addHandler(event, handler);
    }

    /**
     * Remove a client event handler for the specified event type.
     *
     * @param domain  the domain of the client handler to remove, or null to remove
     *                from unnamed clients
     * @param event   the event type
     * @param handler the handler ref to be removed
     */
    public void removeClientHandler(String domain, ProviderEvent event, Consumer<EventDetails> handler) {
        domain = Optional.ofNullable(domain).orElse(DEFAULT_CLIENT_UUID);
        this.handlerStores.get(domain).removeHandler(event, handler);
    }

    /**
     * Add a global event handler of the specified event type.
     *
     * @param event   the event type
     * @param handler the handler to be added
     */
    public void addGlobalHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        this.globalHandlerStore.addHandler(event, handler);
    }

    /**
     * Remove a global event handler for the specified event type.
     *
     * @param event   the event type
     * @param handler the handler ref to be removed
     */
    public void removeGlobalHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        this.globalHandlerStore.removeHandler(event, handler);
    }

    /**
     * Get all domain names for which we have event handlers registered.
     *
     * @return set of domain names
     */
    public Set<String> getAllDomainNames() {
        return new HashSet<>(this.handlerStores.keySet());
    }

    /**
     * Run the passed handler on the taskExecutor.
     *
     * @param handler      the handler to run
     * @param eventDetails the event details
     */
    public void runHandler(Consumer<EventDetails> handler, EventDetails eventDetails) {
        try {
            taskExecutor.submit(() -> {
                try {
                    handler.accept(eventDetails);
                } catch (Exception e) {
                    log.error("Exception in event handler {}", handler, e);
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Dropped an event handler, the API is shut down");
        }
    }

    /**
     * Process an event a provider emitted. Runs on its own thread, because the thread of the provider must not wait
     * for the API lock.
     *
     * @param emission runs the handlers
     * @return completes when the emission has been processed
     */
    public Awaitable processEmission(Runnable emission) {
        var awaitable = new EmissionAwaitable();
        try {
            emitterExecutor.execute(() -> {
                try {
                    emission.run();
                } catch (Exception e) {
                    log.error("Exception when processing a provider event", e);
                } finally {
                    awaitable.wakeup();
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Dropped a provider event, the API is shut down");
            return Awaitable.FINISHED;
        }
        return awaitable;
    }

    /**
     * Stop processing events and running handlers, and block until either termination has completed
     * or timeout period has elapsed.
     */
    public void shutdown() {
        // emissions hand handlers to the task executor, so they have to finish first
        shutdown(emitterExecutor, "Emitter");
        shutdown(taskExecutor, "Task");
    }

    private static void shutdown(ExecutorService executor, String name) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("{} executor did not terminate before the timeout period had elapsed", name);
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // Handler store maintains a set of handlers for each event type.
    // Each client in the SDK gets it's own handler store, which is lazily
    // instantiated when a handler is added to that client.
    static class HandlerStore {

        private final Map<ProviderEvent, Collection<Consumer<EventDetails>>> handlerMap;

        HandlerStore() {
            handlerMap = new ConcurrentHashMap<>();
            handlerMap.put(ProviderEvent.PROVIDER_READY, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_ERROR, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_STALE, new ConcurrentLinkedQueue<>());
        }

        void addHandler(ProviderEvent event, Consumer<EventDetails> handler) {
            handlerMap.get(event).add(handler);
        }

        void removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
            handlerMap.get(event).remove(handler);
        }
    }
}
