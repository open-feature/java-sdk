package dev.openfeature.api;

import dev.openfeature.api.exceptions.OpenFeatureError;
import java.util.List;

/**
 * The entry point of OpenFeature: holds providers, hooks, evaluation context and event handlers, and creates
 * {@link Client}s.
 *
 * <p>This artifact has no implementation. An SDK on the class path is found through {@link java.util.ServiceLoader},
 * see {@link dev.openfeature.api.spi.OpenFeatureSdk}. Without an SDK, evaluations return the default value and setting
 * a provider fails.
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
 * @see <a href="https://openfeature.dev/specification/sections/flag-evaluation#18-isolated-api-instances">
 *     Spec &sect;1.8 &mdash; Isolated API Instances</a>
 */
public interface OpenFeatureAPI extends EventBus<OpenFeatureAPI> {

    /**
     * Returns the global singleton.
     *
     * @return the singleton instance
     * @throws IllegalStateException if more than one SDK is on the class path, or the SDK can't be loaded
     */
    static OpenFeatureAPI getInstance() {
        return InstalledSdk.get().globalApi();
    }

    /**
     * Creates and returns a new, independent {@link OpenFeatureAPI} instance with fully isolated
     * state (providers, hooks, evaluation context, event handlers, transaction context
     * propagators).
     *
     * @return a new instance
     * @throws IllegalStateException if more than one SDK is on the class path, or the SDK can't be loaded
     * @apiNote This API is experimental and subject to change.
     * @see <a href="https://openfeature.dev/specification/sections/flag-evaluation#18-isolated-api-instances">
     *     Spec &sect;1.8 &mdash; Isolated API Instances</a>
     */
    static OpenFeatureAPI createIsolated() {
        return InstalledSdk.get().createApi();
    }

    /**
     * Get metadata about the default provider.
     *
     * @return the provider metadata
     */
    Metadata getProviderMetadata();

    /**
     * Get metadata about a registered provider using the client name.
     * An unbound or empty client name will return metadata from the default provider.
     *
     * @param domain an identifier which logically binds clients with providers
     * @return the provider metadata
     */
    Metadata getProviderMetadata(String domain);

    /**
     * A factory function for creating new, OpenFeature client.
     * Clients can contain their own state (e.g. logger, hook, context).
     * Multiple clients can be used to segment feature flag configuration.
     * All un-named or unbound clients use the default provider.
     *
     * @return a new client instance
     */
    Client getClient();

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
    Client getClient(String domain);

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
    Client getClient(String domain, String version);

    /**
     * Sets the global evaluation context, which will be used for all evaluations.
     *
     * @param evaluationContext the context
     * @return api instance
     */
    OpenFeatureAPI setEvaluationContext(EvaluationContext evaluationContext);

    /**
     * Gets the global evaluation context, which will be used for all evaluations.
     *
     * @return evaluation context
     */
    EvaluationContext getEvaluationContext();

    /**
     * Return the transaction context propagator.
     */
    TransactionContextPropagator getTransactionContextPropagator();

    /**
     * Sets the transaction context propagator.
     *
     * @throws IllegalArgumentException if {@code transactionContextPropagator} is null
     */
    void setTransactionContextPropagator(TransactionContextPropagator transactionContextPropagator);

    /**
     * Sets the transaction context using the registered transaction context propagator.
     */
    void setTransactionContext(EvaluationContext evaluationContext);

    /**
     * Set the default provider.
     */
    void setProvider(FeatureProvider provider);

    /**
     * Add a provider for a domain.
     *
     * @param domain   The domain to bind the provider to.
     * @param provider The provider to set.
     */
    void setProvider(String domain, FeatureProvider provider);

    /**
     * Sets the default provider and waits for its initialization to complete.
     *
     * <p>Note: If the provider fails during initialization, an {@link OpenFeatureError} will be thrown.
     * It is recommended to wrap this call in a try-catch block to handle potential initialization failures gracefully.
     *
     * @param provider the {@link FeatureProvider} to set as the default.
     * @throws OpenFeatureError if the provider fails during initialization.
     */
    void setProviderAndWait(FeatureProvider provider) throws OpenFeatureError;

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
    void setProviderAndWait(String domain, FeatureProvider provider) throws OpenFeatureError;

    /**
     * Return the default provider.
     */
    FeatureProvider getProvider();

    /**
     * Fetch a provider for a domain. If not found, return the default.
     *
     * @param domain The domain to look for.
     * @return A named {@link FeatureProvider}
     */
    FeatureProvider getProvider(String domain);

    /**
     * Adds hooks for globally, used for all evaluations.
     * Hooks are run in the order they're added in the before stage. They are run in reverse order for all other stages.
     *
     * @param hooks The hook to add.
     */
    void addHooks(Hook... hooks);

    /**
     * Fetch the hooks associated to this client.
     *
     * @return A list of {@link Hook}s.
     */
    List<Hook> getHooks();

    /**
     * Removes all hooks.
     */
    void clearHooks();

    /**
     * Shut down and reset the current status of OpenFeature API.
     * This call cleans up all active providers and attempts to shut down internal
     * event handling mechanisms.
     * Once shut down is complete, API is reset and ready to use again.
     */
    void shutdown();
}
