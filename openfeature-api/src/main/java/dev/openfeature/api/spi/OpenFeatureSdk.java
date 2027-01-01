package dev.openfeature.api.spi;

import dev.openfeature.api.OpenFeatureAPI;

/**
 * Service interface of an SDK. An implementation is registered under this name for
 * {@link java.util.ServiceLoader}, and there must be only one.
 */
public interface OpenFeatureSdk {

    /**
     * Creates an independent API. Called once for {@link OpenFeatureAPI#getInstance()} and every time for
     * {@link OpenFeatureAPI#createIsolated()}.
     *
     * @return a new API without providers, hooks and context
     */
    OpenFeatureAPI createApi();
}
