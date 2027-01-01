package dev.openfeature.sdk;

import dev.openfeature.sdk.internal.AutoCloseableReentrantReadWriteLock;
import dev.openfeature.sdk.internal.ConfigurableThreadFactory;
import dev.openfeature.sdk.internal.TriConsumer;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import lombok.extern.slf4j.Slf4j;

/**
 * Abstract EventProvider. Providers must extend this class to support events.
 * Emit events with {@link #emit(ProviderEvent, ProviderEventDetails)}. Please
 * note that the SDK will automatically emit
 * {@link ProviderEvent#PROVIDER_READY } or
 * {@link ProviderEvent#PROVIDER_ERROR } accordingly when
 * {@link FeatureProvider#initialize(EvaluationContext)} completes successfully
 * or with error, so these events need not be emitted manually during
 * initialization. A status-changing event processed during initialization takes precedence
 * over the automatic ready status and notification after successful initialization.
 *
 * @see FeatureProvider
 */
@Slf4j
public abstract class EventProvider implements FeatureProvider {
    private EventProviderListener eventProviderListener;
    private final List<BiConsumer<ProviderEvent, ProviderEventDetails>> eventObservers = new CopyOnWriteArrayList<>();
    private final ExecutorService emitterExecutor;

    /** Creates a provider with concurrent asynchronous event delivery. */
    public EventProvider() {
        this(Executors.newCachedThreadPool(new ConfigurableThreadFactory("openfeature-event-emitter-thread", true)));
    }

    /**
     * Creates a provider using the supplied executor for asynchronous event delivery.
     *
     * <p>The provider owns the executor and shuts it down in {@link #shutdown()}.
     *
     * @param emitterExecutor executor used to deliver events
     */
    protected EventProvider(ExecutorService emitterExecutor) {
        this.emitterExecutor = Objects.requireNonNull(emitterExecutor);
    }

    void setEventProviderListener(EventProviderListener eventProviderListener) {
        this.eventProviderListener = eventProviderListener;
    }

    // Bundles onEmit and lock into a single volatile reference so they are always read atomically:
    // a non-null attachment guarantees a non-null lock.
    private static final class Attachment {
        final TriConsumer<EventProvider, ProviderEvent, ProviderEventDetails> onEmit;
        final AutoCloseableReentrantReadWriteLock lock;

        Attachment(
                TriConsumer<EventProvider, ProviderEvent, ProviderEventDetails> onEmit,
                AutoCloseableReentrantReadWriteLock lock) {
            this.onEmit = onEmit;
            this.lock = lock;
        }
    }

    private final AtomicReference<Attachment> attachment = new AtomicReference<>(null);

    /**
     * "Attach" this EventProvider to an SDK, which allows events to propagate from this provider.
     *
     * @param onEmit the function to run when a provider emits events.
     * @param lock   the API instance's read/write lock for thread safety.
     * @throws IllegalStateException if attempted to bind a new emitter for already bound provider
     */
    void attach(
            TriConsumer<EventProvider, ProviderEvent, ProviderEventDetails> onEmit,
            AutoCloseableReentrantReadWriteLock lock) {
        Attachment newAttachment = new Attachment(onEmit, lock);
        if (!this.attachment.compareAndSet(null, newAttachment)) {
            throw new IllegalStateException("Provider " + this.getMetadata().getName() + " is already attached.");
        }
    }

    /**
     * "Detach" this EventProvider from an SDK, stopping propagation of all events.
     */
    void detach() {
        this.attachment.set(null);
    }

    /**
     * Add a provider event observer.
     *
     * <p>Observers are invoked whenever this provider emits an event and are intended for advanced
     * provider composition scenarios.
     *
     * @param observer observer callback
     */
    public void addEventObserver(BiConsumer<ProviderEvent, ProviderEventDetails> observer) {
        if (observer != null) {
            eventObservers.add(observer);
        }
    }

    /**
     * Remove a previously registered provider event observer.
     *
     * @param observer observer callback
     */
    public void removeEventObserver(BiConsumer<ProviderEvent, ProviderEventDetails> observer) {
        if (observer != null) {
            eventObservers.remove(observer);
        }
    }

    /**
     * Stop the event emitter executor and block until either termination has completed
     * or timeout period has elapsed.
     */
    @Override
    public void shutdown() {
        emitterExecutor.shutdown();
        try {
            if (!emitterExecutor.awaitTermination(EventSupport.SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("Emitter executor did not terminate before the timeout period had elapsed");
                emitterExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            emitterExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Emit the specified {@link ProviderEvent}.
     *
     * @param event   The event type
     * @param details The details of the event
     */
    public Awaitable emit(final ProviderEvent event, final ProviderEventDetails details) {
        final var localEventProviderListener = this.eventProviderListener;
        final var localAttachment = this.attachment.get();
        final var localEventObservers = this.eventObservers;

        if (localEventProviderListener == null && localAttachment == null && localEventObservers.isEmpty()) {
            return Awaitable.FINISHED;
        }

        final var awaitable = new Awaitable();

        // These calls need to be executed on a different thread to prevent deadlocks when the provider initialization
        // relies on a ready event to be emitted
        emitterExecutor.submit(() -> {
            // Lock is only needed when attached to an API instance. A non-null attachment always
            // carries a non-null lock, so no null check on the lock itself is required.
            try (var ignored = localAttachment != null ? localAttachment.lock.readLockAutoCloseable() : null) {
                if (localEventProviderListener != null) {
                    localEventProviderListener.onEmit(event, details);
                }
                if (localAttachment != null) {
                    localAttachment.onEmit.accept(this, event, details);
                }
                for (BiConsumer<ProviderEvent, ProviderEventDetails> observer : localEventObservers) {
                    try {
                        observer.accept(event, details);
                    } catch (Exception e) {
                        log.error("Exception in provider event observer {}", observer, e);
                    }
                }
            } finally {
                awaitable.wakeup();
            }
        });

        return awaitable;
    }

    /**
     * Establish an explicit initialization outcome and queue its event notification.
     *
     * <p>Call once during initialization, before allowing subsequent status transitions. The SDK
     * records this outcome synchronously and suppresses its automatic initialization status and
     * notification. Exceptions from initialization still propagate to callers waiting for it.
     * Delivery of this event and subsequent events must use an ordered asynchronous executor.
     *
     * @param event ready, stale, or error initialization event
     * @param details event details, including the error code for an error outcome
     * @return an awaitable for asynchronous event delivery; do not await while holding the API lock
     */
    protected Awaitable emitInitializationEvent(ProviderEvent event, ProviderEventDetails details) {
        if (event != ProviderEvent.PROVIDER_READY
                && event != ProviderEvent.PROVIDER_STALE
                && event != ProviderEvent.PROVIDER_ERROR) {
            throw new IllegalArgumentException("Initialization requires a ready, stale, or error event");
        }
        final var listener = this.eventProviderListener;
        if (listener != null) {
            listener.onInitializationEvent(event, details);
        }
        return emit(event, details);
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
