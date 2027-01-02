package dev.openfeature.sdk;

import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Holds base configuration for the OpenFeature library.
 *
 * <p>Most applications should use the global singleton via {@link #getInstance()}; configuration
 * there is shared across all {@link Client}s. For dependency-injection frameworks, testing, or
 * multi-tenant scenarios that need fully independent state (providers, hooks, evaluation context,
 * event handlers, transaction context propagators), create isolated instances via
 * {@link #createIsolated()}.
 *
 * <p><strong>Note:</strong> Isolated API instances (per spec section 1.8) are experimental and
 * subject to change.
 *
 * <p>This class keeps no state. Everything set here is set in the 2.0 {@link dev.openfeature.api.OpenFeatureAPI}, and
 * the other way round.
 *
 * @see <a href="https://openfeature.dev/specification/sections/flag-evaluation#18-isolated-api-instances">
 *     Spec &sect;1.8 &mdash; Isolated API Instances</a>
 * @deprecated Use {@link dev.openfeature.api.OpenFeatureAPI}.
 */
@Deprecated
public class OpenFeatureAPI implements EventBus<OpenFeatureAPI> {

    final dev.openfeature.api.OpenFeatureAPI engine;

    /**
     * Creates and returns a new, independent {@link OpenFeatureAPI} instance with fully isolated
     * state (providers, hooks, evaluation context, event handlers, transaction context
     * propagators).
     *
     * @apiNote This API is experimental and subject to change.
     * @see <a href="https://openfeature.dev/specification/sections/flag-evaluation#18-isolated-api-instances">
     *     Spec &sect;1.8 &mdash; Isolated API Instances</a>
     */
    public static OpenFeatureAPI createIsolated() {
        return new OpenFeatureAPI();
    }

    // Package-private: not part of the public API; use createIsolated().
    OpenFeatureAPI() {
        this(dev.openfeature.api.OpenFeatureAPI.createIsolated());
    }

    private OpenFeatureAPI(dev.openfeature.api.OpenFeatureAPI engine) {
        this.engine = engine;
    }

    private static class SingletonHolder {
        private static final OpenFeatureAPI INSTANCE =
                new OpenFeatureAPI(dev.openfeature.api.OpenFeatureAPI.getInstance());
    }

    /**
     * Provisions the {@link OpenFeatureAPI} singleton (if needed) and returns it.
     *
     * @return The singleton instance.
     */
    public static OpenFeatureAPI getInstance() {
        return SingletonHolder.INSTANCE;
    }

    /**
     * Get metadata about the default provider.
     *
     * @return the provider metadata
     */
    public Metadata getProviderMetadata() {
        return getProvider().getMetadata();
    }

    /**
     * Get metadata about a registered provider using the client name.
     * An unbound or empty client name will return metadata from the default provider.
     *
     * @param domain an identifier which logically binds clients with providers
     * @return the provider metadata
     */
    public Metadata getProviderMetadata(String domain) {
        return getProvider(domain).getMetadata();
    }

    /**
     * A factory function for creating new, OpenFeature client.
     * Clients can contain their own state (e.g. logger, hook, context).
     * Multiple clients can be used to segment feature flag configuration.
     * All un-named or unbound clients use the default provider.
     *
     * @return a new client instance
     */
    public Client getClient() {
        return getClient(null, null);
    }

    /**
     * A factory function for creating new domainless OpenFeature client.
     * Clients can contain their own state (e.g. logger, hook, context).
     * Multiple clients can be used to segment feature flag configuration.
     * If there is already a provider bound to this domain, this provider will be used.
     * Otherwise, the default provider is used until a provider is assigned to that domain.
     *
     * @param domain an identifier which logically binds clients with providers
     * @return a new client instance
     */
    public Client getClient(String domain) {
        return getClient(domain, null);
    }

    /**
     * A factory function for creating new domainless OpenFeature client.
     * Clients can contain their own state (e.g. logger, hook, context).
     * Multiple clients can be used to segment feature flag configuration.
     * If there is already a provider bound to this domain, this provider will be used.
     * Otherwise, the default provider is used until a provider is assigned to that domain.
     *
     * @param domain  a identifier which logically binds clients with providers
     * @param version a version identifier
     * @return a new client instance
     */
    public Client getClient(String domain, String version) {
        return new OpenFeatureClient(this, domain, version);
    }

    /**
     * Sets the global evaluation context, which will be used for all evaluations.
     *
     * @param evaluationContext the context
     * @return api instance
     */
    public OpenFeatureAPI setEvaluationContext(EvaluationContext evaluationContext) {
        engine.setEvaluationContext(ContextV1ToV2.of(evaluationContext));
        return this;
    }

    /**
     * Gets the global evaluation context, which will be used for all evaluations.
     *
     * @return evaluation context
     */
    public EvaluationContext getEvaluationContext() {
        return ContextV2ToV1.of(engine.getEvaluationContext());
    }

    /**
     * Return the transaction context propagator.
     */
    public TransactionContextPropagator getTransactionContextPropagator() {
        return PropagatorV2ToV1.of(engine.getTransactionContextPropagator());
    }

    /**
     * Sets the transaction context propagator.
     *
     * @throws IllegalArgumentException if {@code transactionContextPropagator} is null
     */
    public void setTransactionContextPropagator(TransactionContextPropagator transactionContextPropagator) {
        engine.setTransactionContextPropagator(PropagatorV1ToV2.of(transactionContextPropagator));
    }

    /**
     * Sets the transaction context using the registered transaction context propagator.
     */
    public void setTransactionContext(EvaluationContext evaluationContext) {
        engine.setTransactionContext(ContextV1ToV2.of(evaluationContext));
    }

    /**
     * Set the default provider.
     */
    public void setProvider(FeatureProvider provider) {
        engine.setProvider(ProviderV1ToV2.of(provider));
    }

    /**
     * Add a provider for a domain.
     *
     * @param domain   The domain to bind the provider to.
     * @param provider The provider to set.
     */
    public void setProvider(String domain, FeatureProvider provider) {
        engine.setProvider(domain, ProviderV1ToV2.of(provider));
    }

    /**
     * Sets the default provider and waits for its initialization to complete.
     *
     * <p>Note: If the provider fails during initialization, an {@link OpenFeatureError} will be thrown.
     * It is recommended to wrap this call in a try-catch block to handle potential initialization failures gracefully.
     *
     * @param provider the {@link FeatureProvider} to set as the default.
     * @throws OpenFeatureError if the provider fails during initialization.
     */
    public void setProviderAndWait(FeatureProvider provider) throws OpenFeatureError {
        dev.openfeature.api.FeatureProvider engineProvider = ProviderV1ToV2.of(provider);
        if (engineProvider instanceof ProviderV1ToV2) {
            ((ProviderV1ToV2) engineProvider).holdBackEvents();
        }
        try {
            engine.setProviderAndWait(engineProvider);
        } catch (dev.openfeature.api.exceptions.OpenFeatureError e) {
            throw ToV1.of(e);
        } finally {
            if (engineProvider instanceof ProviderV1ToV2) {
                ((ProviderV1ToV2) engineProvider).releaseEvents();
            }
        }
    }

    /**
     * Add a provider for a domain and wait for initialization to finish.
     *
     * <p>Note: If the provider fails during initialization, an {@link OpenFeatureError} will be thrown.
     * It is recommended to wrap this call in a try-catch block to handle potential initialization failures gracefully.
     *
     * @param domain   The domain to bind the provider to.
     * @param provider The provider to set.
     * @throws OpenFeatureError if the provider fails during initialization.
     */
    public void setProviderAndWait(String domain, FeatureProvider provider) throws OpenFeatureError {
        dev.openfeature.api.FeatureProvider engineProvider = ProviderV1ToV2.of(provider);
        if (engineProvider instanceof ProviderV1ToV2) {
            ((ProviderV1ToV2) engineProvider).holdBackEvents();
        }
        try {
            engine.setProviderAndWait(domain, engineProvider);
        } catch (dev.openfeature.api.exceptions.OpenFeatureError e) {
            throw ToV1.of(e);
        } finally {
            if (engineProvider instanceof ProviderV1ToV2) {
                ((ProviderV1ToV2) engineProvider).releaseEvents();
            }
        }
    }

    /**
     * Return the default provider.
     */
    public FeatureProvider getProvider() {
        return ProviderV2ToV1.of(engine.getProvider());
    }

    /**
     * Fetch a provider for a domain. If not found, return the default.
     *
     * @param domain The domain to look for.
     * @return A named {@link FeatureProvider}
     */
    public FeatureProvider getProvider(String domain) {
        return ProviderV2ToV1.of(engine.getProvider(domain));
    }

    /**
     * Adds hooks for globally, used for all evaluations.
     * Hooks are run in the order they're added in the before stage. They are run in reverse order for all other stages.
     *
     * @param hooks The hook to add.
     */
    public void addHooks(Hook... hooks) {
        for (Hook hook : hooks) {
            engine.addHooks(HookV1ToV2.of(hook));
        }
    }

    /**
     * Fetch the hooks associated to this client.
     *
     * @return A list of {@link Hook}s.
     */
    public List<Hook> getHooks() {
        return engine.getHooks().stream().map(HookV2ToV1::of).collect(Collectors.toList());
    }

    /**
     * Removes all hooks.
     */
    public void clearHooks() {
        engine.clearHooks();
    }

    /**
     * Shut down and reset the current status of OpenFeature API.
     * This call cleans up all active providers and attempts to shut down internal
     * event handling mechanisms.
     * Once shut down is complete, API is reset and ready to use again.
     */
    public void shutdown() {
        engine.shutdown();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI onProviderReady(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_READY, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI onProviderConfigurationChanged(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI onProviderStale(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_STALE, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI onProviderError(Consumer<EventDetails> handler) {
        return this.on(ProviderEvent.PROVIDER_ERROR, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI on(ProviderEvent event, Consumer<EventDetails> handler) {
        engine.on(ToV2.of(event), new HandlerV1ToV2(handler));
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureAPI removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        engine.removeHandler(ToV2.of(event), new HandlerV1ToV2(handler));
        return this;
    }
}
