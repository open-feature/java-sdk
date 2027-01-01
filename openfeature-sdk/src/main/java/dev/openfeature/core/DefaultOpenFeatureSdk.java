package dev.openfeature.core;

import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.spi.OpenFeatureSdk;

/**
 * Makes this SDK known to {@link OpenFeatureAPI}. Public for {@link java.util.ServiceLoader} only.
 */
public final class DefaultOpenFeatureSdk implements OpenFeatureSdk {

    @Override
    public OpenFeatureAPI createApi() {
        return new DefaultOpenFeatureAPI();
    }
}
