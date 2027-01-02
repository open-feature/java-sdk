package dev.openfeature.core;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.Client;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventDetails;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.Hook;
import dev.openfeature.api.ImmutableContext;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.TransactionContextPropagator;
import dev.openfeature.api.exceptions.OpenFeatureError;
import dev.openfeature.core.internal.AutoCloseableLock;
import dev.openfeature.core.internal.AutoCloseableReentrantReadWriteLock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * The state behind one {@link OpenFeatureAPI}, the global one or an isolated one.
 */
@Slf4j
@SuppressWarnings("PMD.UnusedLocalVariable")
class DefaultOpenFeatureAPI implements OpenFeatureAPI {

    /**
     * Global registry tracking which API instance each provider is currently bound to.
     * Used to detect violations of spec requirement 1.8.4 (a provider SHOULD NOT be
     * registered with more than one API instance simultaneously).
     *
     * <p>Backed by a {@link WeakHashMap} so providers that are discarded without explicit
     * deregistration do not pin the API instance in memory.
     */
    private static final Map<FeatureProvider, DefaultOpenFeatureAPI> GLOBAL_PROVIDER_REGISTRY =
            Collections.synchronizedMap(new WeakHashMap<>());

    // package-private multi-read/single-write lock (instance-level for isolation)
    final AutoCloseableReentrantReadWriteLock lock;
    private final ConcurrentLinkedQueue<Hook> apiHooks;
    private ProviderRepository providerRepository;
    private EventSupport eventSupport;
    private final AtomicReference<EvaluationContext> evaluationContext = new AtomicReference<>();
    private TransactionContextPropagator transactionContextPropagator;

    DefaultOpenFeatureAPI() {
        this(new AutoCloseableReentrantReadWriteLock());
    }

    // Package-private constructor for testing with a custom lock.
    DefaultOpenFeatureAPI(AutoCloseableReentrantReadWriteLock lock) {
        this.lock = lock;
        apiHooks = new ConcurrentLinkedQueue<>();
        providerRepository = new ProviderRepository(this);
        eventSupport = new EventSupport();
        transactionContextPropagator = new NoOpTransactionContextPropagator();
    }

    @Override
    public Metadata getProviderMetadata() {
        return getProvider().getMetadata();
    }

    @Override
    public Metadata getProviderMetadata(String domain) {
        return getProvider(domain).getMetadata();
    }

    @Override
    public Client getClient() {
        return getClient(null, null);
    }

    @Override
    public Client getClient(String domain) {
        return getClient(domain, null);
    }

    @Override
    public Client getClient(String domain, String version) {
        return new OpenFeatureClient(this, domain, version);
    }

    @Override
    public OpenFeatureAPI setEvaluationContext(EvaluationContext evaluationContext) {
        this.evaluationContext.set(evaluationContext);
        return this;
    }

    @Override
    public EvaluationContext getEvaluationContext() {
        return evaluationContext.get();
    }

    @Override
    public TransactionContextPropagator getTransactionContextPropagator() {
        try (AutoCloseableLock ignored = lock.readLockAutoCloseable()) {
            return this.transactionContextPropagator;
        }
    }

    @Override
    public void setTransactionContextPropagator(TransactionContextPropagator transactionContextPropagator) {
        if (transactionContextPropagator == null) {
            throw new IllegalArgumentException("Transaction context propagator cannot be null");
        }
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            this.transactionContextPropagator = transactionContextPropagator;
        }
    }

    /**
     * Returns the currently defined transaction context using the registered transaction
     * context propagator.
     *
     * @return {@link EvaluationContext} The current transaction context
     */
    EvaluationContext getTransactionContext() {
        return this.transactionContextPropagator.getTransactionContext();
    }

    @Override
    public void setTransactionContext(EvaluationContext evaluationContext) {
        this.transactionContextPropagator.setTransactionContext(evaluationContext);
    }

    @Override
    public void setProvider(FeatureProvider provider) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            providerRepository.setProvider(
                    provider,
                    manager -> attachEventProvider(manager, eventSupport),
                    manager -> emitReady(manager, eventSupport),
                    this::detachEventProvider,
                    (failedProvider, error) -> {},
                    false);
        }
    }

    @Override
    public void setProvider(String domain, FeatureProvider provider) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            providerRepository.setProvider(
                    domain,
                    provider,
                    manager -> attachEventProvider(manager, eventSupport),
                    manager -> emitReady(manager, eventSupport),
                    this::detachEventProvider,
                    (failedProvider, error) -> {},
                    false);
        }
    }

    @Override
    public void setProviderAndWait(FeatureProvider provider) throws OpenFeatureError {
        // not under the lock while waiting, because a provider may emit an event in initialize and wait for it
        final ProviderRepository repository;
        final EventSupport events;
        try (AutoCloseableLock ignored = lock.readLockAutoCloseable()) {
            repository = providerRepository;
            events = eventSupport;
        }
        try {
            repository.setProvider(
                    provider,
                    manager -> attachEventProvider(manager, events),
                    manager -> emitReady(manager, events),
                    this::detachEventProvider,
                    DefaultOpenFeatureAPI::throwError,
                    true);
        } finally {
            // the handlers for the events of the initialization have their turn before the caller goes on
            events.awaitEmitted();
        }
    }

    @Override
    public void setProviderAndWait(String domain, FeatureProvider provider) throws OpenFeatureError {
        // not under the lock while waiting, because a provider may emit an event in initialize and wait for it
        final ProviderRepository repository;
        final EventSupport events;
        try (AutoCloseableLock ignored = lock.readLockAutoCloseable()) {
            repository = providerRepository;
            events = eventSupport;
        }
        try {
            repository.setProvider(
                    domain,
                    provider,
                    manager -> attachEventProvider(manager, events),
                    manager -> emitReady(manager, events),
                    this::detachEventProvider,
                    DefaultOpenFeatureAPI::throwError,
                    true);
        } finally {
            // the handlers for the events of the initialization have their turn before the caller goes on
            events.awaitEmitted();
        }
    }

    private void attachEventProvider(FeatureProviderStateManager stateManager, EventSupport events) {
        FeatureProvider provider = stateManager.getProvider();
        if (provider instanceof EventProvider) {
            // the event support of the registration: after a shutdown, events of old providers go nowhere
            ((EventProvider) provider).attach((event, details) -> emit(stateManager, events, event, details));
        }
    }

    private Awaitable emit(
            FeatureProviderStateManager stateManager,
            EventSupport events,
            ProviderEvent event,
            ProviderEventDetails details) {
        if (stateManager.isClosed()) {
            return Awaitable.FINISHED;
        }
        FeatureProvider provider = stateManager.getProvider();
        // asked for here, on the thread of the provider, and not while handlers wait for it
        final String providerName =
                Optional.ofNullable(provider.getMetadata()).map(Metadata::name).orElse(null);
        return events.emit(
                () -> stateManager.changeState(event, details),
                emission -> runHandlersForProvider(provider, providerName, event, details, emission));
    }

    private void emitReady(FeatureProviderStateManager stateManager, EventSupport events) {
        emit(
                stateManager,
                events,
                ProviderEvent.PROVIDER_READY,
                ProviderEventDetails.builder().build());
    }

    private void detachEventProvider(FeatureProvider provider) {
        if (provider instanceof EventProvider) {
            ((EventProvider) provider).detach();
        }
    }

    private static void throwError(FeatureProvider provider, OpenFeatureError exception) {
        throw exception;
    }

    @Override
    public FeatureProvider getProvider() {
        return providerRepository.getProvider();
    }

    @Override
    public FeatureProvider getProvider(String domain) {
        return providerRepository.getProvider(domain);
    }

    @Override
    public void addHooks(Hook... hooks) {
        this.apiHooks.addAll(Arrays.asList(hooks));
    }

    @Override
    public List<Hook> getHooks() {
        return new ArrayList<>(this.apiHooks);
    }

    /**
     * Returns a reference to the collection of {@link Hook}s.
     *
     * @return The collection of {@link Hook}s.
     */
    Collection<Hook> getMutableHooks() {
        return this.apiHooks;
    }

    @Override
    public void clearHooks() {
        this.apiHooks.clear();
    }

    /**
     * Registers a provider with the global registry, throwing if it is already
     * bound to a different API instance (spec requirement 1.8.4).
     *
     * @throws IllegalStateException if the provider is already bound to a different API instance
     */
    void registerGlobalProvider(FeatureProvider provider) {
        synchronized (GLOBAL_PROVIDER_REGISTRY) {
            DefaultOpenFeatureAPI existing = GLOBAL_PROVIDER_REGISTRY.get(provider);
            if (existing != null && existing != this) {
                throw new IllegalStateException("Provider "
                        + ProviderNames.of(provider)
                        + " is already registered with another API instance. "
                        + "A provider SHOULD NOT be bound to more than one API instance "
                        + "simultaneously (spec requirement 1.8.4).");
            }
            GLOBAL_PROVIDER_REGISTRY.put(provider, this);
        }
    }

    /**
     * Removes the provider from the global registry if this instance is the current owner.
     */
    void deregisterGlobalProvider(FeatureProvider provider) {
        GLOBAL_PROVIDER_REGISTRY.remove(provider, this);
    }

    @Override
    public void shutdown() {
        List<FeatureProviderStateManager> managersToShutdown;
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            // Mark repository as shutting down while holding lock.
            // This ensures setProvider calls will throw IllegalStateException.
            managersToShutdown = providerRepository.prepareShutdown();
        }

        if (managersToShutdown != null) {
            // Complete shutdown without holding lock to avoid deadlock.
            // Pending tasks (e.g., initializeProvider) may need the read lock to emit events.
            providerRepository.completeShutdown(managersToShutdown);
            managersToShutdown.forEach(manager -> detachEventProvider(manager.getProvider()));
            eventSupport.shutdown();

            try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
                providerRepository = new ProviderRepository(this);
                eventSupport = new EventSupport();
                clearHooks();
                setEvaluationContext(ImmutableContext.EMPTY);
                setTransactionContextPropagator(new NoOpTransactionContextPropagator());
            }
        }
    }

    @Override
    public OpenFeatureAPI onProviderReady(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_READY, handler);
    }

    @Override
    public OpenFeatureAPI onProviderConfigurationChanged(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, handler);
    }

    @Override
    public OpenFeatureAPI onProviderStale(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_STALE, handler);
    }

    @Override
    public OpenFeatureAPI onProviderError(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_ERROR, handler);
    }

    @Override
    public OpenFeatureAPI on(ProviderEvent event, Consumer<EventDetails> handler) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            this.eventSupport.addGlobalHandler(event, handler);
            return this;
        }
    }

    @Override
    public OpenFeatureAPI removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            this.eventSupport.removeGlobalHandler(event, handler);
        }
        return this;
    }

    void removeHandler(String domain, ProviderEvent event, Consumer<EventDetails> handler) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            eventSupport.removeClientHandler(domain, event, handler);
        }
    }

    void addHandler(String domain, ProviderEvent event, Consumer<EventDetails> handler) {
        try (AutoCloseableLock ignored = lock.writeLockAutoCloseable()) {
            eventSupport.addClientHandler(
                    domain, event, handler, () -> matchesEvent(providerRepository.getProviderState(domain), event));
        }
    }

    private static boolean matchesEvent(ProviderState state, ProviderEvent event) {
        return state == ProviderState.READY && event == ProviderEvent.PROVIDER_READY
                || state == ProviderState.STALE && event == ProviderEvent.PROVIDER_STALE
                || state == ProviderState.ERROR && event == ProviderEvent.PROVIDER_ERROR;
    }

    FeatureProviderStateManager getFeatureProviderStateManager(String domain) {
        return providerRepository.getFeatureProviderStateManager(domain);
    }

    /**
     * Runs the handlers associated with a particular provider.
     *
     * @param provider the provider from where this event originated
     * @param providerName the name of the provider, or null
     * @param event    the event type
     * @param details  the event details
     * @param emission the number of the event
     */
    private void runHandlersForProvider(
            FeatureProvider provider,
            String providerName,
            ProviderEvent event,
            ProviderEventDetails details,
            long emission) {
        try (AutoCloseableLock ignored = lock.readLockAutoCloseable()) {

            List<String> domainsForProvider = providerRepository.getDomainsForProvider(provider);

            // run the global handlers
            eventSupport.runGlobalHandlers(event, toEventDetails(details, providerName, null), emission);

            // run the handlers associated with domains for this provider
            domainsForProvider.forEach(domain -> eventSupport.runClientHandlers(
                    domain, event, toEventDetails(details, providerName, domain), emission));

            if (providerRepository.isDefaultProvider(provider)) {
                // run handlers for clients that have no bound providers (since this is the default)
                Set<String> allDomainNames = eventSupport.getAllDomainNames();
                Set<String> boundDomains = providerRepository.getAllBoundDomains();
                allDomainNames.removeAll(boundDomains);
                allDomainNames.forEach(domain -> eventSupport.runClientHandlers(
                        domain, event, toEventDetails(details, providerName, domain), emission));
            }
        }
    }

    static EventDetails toEventDetails(ProviderEventDetails details, String providerName, String domain) {
        return EventDetails.builder()
                .domain(domain)
                .providerName(providerName)
                .flagsChanged(details.flagsChanged())
                .eventMetadata(details.eventMetadata())
                .message(details.message())
                .errorCode(details.errorCode())
                .build();
    }
}
