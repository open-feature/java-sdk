package dev.openfeature.core;

import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.Metadata;

/**
 * Names providers in logs and messages.
 */
final class ProviderNames {

    private ProviderNames() {}

    /**
     * Returns the name from the metadata, which also fits providers that wrap another one.
     *
     * @param provider the provider
     * @return the name, or the class name if the provider has none
     */
    static String of(FeatureProvider provider) {
        Metadata metadata = provider.getMetadata();
        return metadata == null || metadata.name() == null ? provider.getClass().getName() : metadata.name();
    }
}
