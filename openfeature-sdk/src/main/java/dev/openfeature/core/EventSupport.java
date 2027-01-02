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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/**
 * Util class for storing and running handlers.
 */
@Slf4j
class EventSupport {

    public static final int SHUTDOWN_TIMEOUT_SECONDS = 3;

    // not Awaitable.FINISHED, which tells a provider that nobody has taken notice of its event
    private static final Awaitable NOTHING_TO_DO = () -> {};

    // we use a v4 uuid as a "placeholder" for anonymous clients, since
    // ConcurrentHashMap doesn't support nulls
    private static final String DEFAULT_CLIENT_UUID = UUID.randomUUID().toString();
    private final Map<String, HandlerStore> handlerStores = new ConcurrentHashMap<>();
    private final HandlerStore globalHandlerStore = new HandlerStore();
    private final ExecutorService emitterExecutor =
            Executors.newCachedThreadPool(new ConfigurableThreadFactory("openfeature-event-emitter-thread", true));
    private final SerialExecutor emissions = new SerialExecutor(emitterExecutor);
    private final ExecutorService taskExecutor =
            Executors.newCachedThreadPool(new ConfigurableThreadFactory("openfeature-event-handler-thread", true));

    // The state change of an event, its place in the queue and the registration of handlers exclude each other. So a
    // new
    // handler either finds the state or gets the event. No code of providers or handlers runs under this lock.
    private final Object order = new Object();
    private long emitted;
    private int handlerCount;
    private Awaitable lastEmission = Awaitable.FINISHED;

    /**
     * Run all the event handlers associated with this domain.
     * If the domain is null, handlers attached to unnamed clients will run.
     *
     * @param domain       the domain to run event handlers for, or null
     * @param event        the event type
     * @param eventDetails the event details
     * @param emission     the number of the event, handlers that were added later don't get it
     */
    public void runClientHandlers(String domain, ProviderEvent event, EventDetails eventDetails, long emission) {
        domain = Optional.ofNullable(domain).orElse(DEFAULT_CLIENT_UUID);

        // run handlers if they exist
        Optional.ofNullable(handlerStores.get(domain))
                .map(store -> store.handlerMap.get(event))
                .ifPresent(handlers -> handlers.forEach(handler -> handler.run(eventDetails, emission)));
    }

    /**
     * Run all the API (global) event handlers.
     *
     * @param event        the event type
     * @param eventDetails the event details
     * @param emission     the number of the event, handlers that were added later don't get it
     */
    public void runGlobalHandlers(ProviderEvent event, EventDetails eventDetails, long emission) {
        globalHandlerStore.handlerMap.get(event).forEach(handler -> handler.run(eventDetails, emission));
    }

    /**
     * Add a handler for the specified domain, or all unnamed clients.
     *
     * @param domain  the domain to add handlers for, or else unnamed
     * @param event   the event type
     * @param handler the handler function to run
     * @param inState tells whether the provider already is in the state associated with the event, the handler runs
     *                immediately then
     */
    public void addClientHandler(
            String domain, ProviderEvent event, Consumer<EventDetails> handler, BooleanSupplier inState) {
        final String name = Optional.ofNullable(domain).orElse(DEFAULT_CLIENT_UUID);

        // lazily create and cache a HandlerStore if it doesn't exist
        HandlerStore store = Optional.ofNullable(this.handlerStores.get(name)).orElseGet(() -> {
            HandlerStore newStore = new HandlerStore();
            this.handlerStores.put(name, newStore);
            return newStore;
        });
        synchronized (order) {
            OrderedHandler added = new OrderedHandler(handler, emitted);
            if (inState.getAsBoolean()) {
                added.run(EventDetails.builder().domain(domain).build());
            }
            store.addHandler(event, added);
            handlerCount++;
        }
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
        synchronized (order) {
            if (this.handlerStores.get(domain).removeHandler(event, handler)) {
                handlerCount--;
            }
        }
    }

    /**
     * Add a global event handler of the specified event type.
     *
     * @param event   the event type
     * @param handler the handler to be added
     */
    public void addGlobalHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        synchronized (order) {
            this.globalHandlerStore.addHandler(event, new OrderedHandler(handler, emitted));
            handlerCount++;
        }
    }

    /**
     * Remove a global event handler for the specified event type.
     *
     * @param event   the event type
     * @param handler the handler ref to be removed
     */
    public void removeGlobalHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        synchronized (order) {
            if (this.globalHandlerStore.removeHandler(event, handler)) {
                handlerCount--;
            }
        }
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
     * Process an event. The state changes on the calling thread, handlers run later and in the order of the events.
     *
     * @param stateChange changes the state and returns what is left to do outside of the lock
     * @param handlers    runs the handlers for the event with the given number
     * @return completes when the event has been handed to the handlers
     */
    public Awaitable emit(Supplier<Runnable> stateChange, LongConsumer handlers) {
        final Runnable rest;
        final Awaitable processed;
        synchronized (order) {
            rest = stateChange.get();
            final long emission = ++emitted;
            if (handlerCount == 0) {
                // handlers that are added later don't get this event
                processed = NOTHING_TO_DO;
            } else {
                processed = enqueue(() -> handlers.accept(emission));
                lastEmission = processed;
            }
        }
        rest.run();
        return processed;
    }

    /**
     * Blocks until the events emitted so far have been handed to the handlers.
     */
    public void awaitEmitted() {
        final Awaitable last;
        synchronized (order) {
            last = lastEmission;
        }
        last.await();
    }

    private Awaitable enqueue(Runnable task) {
        var awaitable = new EmissionAwaitable();
        try {
            emissions.execute(() -> {
                try {
                    task.run();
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

    /**
     * A handler that gets its events one after the other. It may be slow without holding up other handlers.
     */
    private final class OrderedHandler {
        private final Consumer<EventDetails> handler;
        private final long addedAfter;
        private final SerialExecutor executor = new SerialExecutor(taskExecutor);

        OrderedHandler(Consumer<EventDetails> handler, long addedAfter) {
            this.handler = handler;
            this.addedAfter = addedAfter;
        }

        void run(EventDetails eventDetails, long emission) {
            if (emission > addedAfter) {
                run(eventDetails);
            }
        }

        void run(EventDetails eventDetails) {
            try {
                executor.execute(() -> {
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
    }

    // Handler store maintains a set of handlers for each event type.
    // Each client in the SDK gets it's own handler store, which is lazily
    // instantiated when a handler is added to that client.
    static class HandlerStore {

        private final Map<ProviderEvent, Collection<OrderedHandler>> handlerMap;

        HandlerStore() {
            handlerMap = new ConcurrentHashMap<>();
            handlerMap.put(ProviderEvent.PROVIDER_READY, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_ERROR, new ConcurrentLinkedQueue<>());
            handlerMap.put(ProviderEvent.PROVIDER_STALE, new ConcurrentLinkedQueue<>());
        }

        void addHandler(ProviderEvent event, OrderedHandler handler) {
            handlerMap.get(event).add(handler);
        }

        boolean removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
            Collection<OrderedHandler> handlers = handlerMap.get(event);
            return handlers.stream()
                    .filter(added -> added.handler.equals(handler))
                    .findFirst()
                    .map(handlers::remove)
                    .orElse(false);
        }
    }
}
