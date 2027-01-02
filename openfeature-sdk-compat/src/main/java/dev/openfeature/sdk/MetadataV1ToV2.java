package dev.openfeature.sdk;

/**
 * Carries the metadata of a 1.x provider through the 2.0 engine, so that 1.x code gets back the same object. Some
 * providers return their own subtypes.
 */
final class MetadataV1ToV2 implements dev.openfeature.api.Metadata {
    private final Metadata metadata;
    private final String fallbackName;

    private MetadataV1ToV2(Metadata metadata, String fallbackName) {
        this.metadata = metadata;
        this.fallbackName = fallbackName;
    }

    /**
     * Returns the metadata of a provider. Without metadata, the 2.0 engine sees the class of the provider as its name
     * instead of the class of the adapter.
     */
    static dev.openfeature.api.Metadata of(FeatureProvider provider) {
        return new MetadataV1ToV2(provider.getMetadata(), provider.getClass().getName());
    }

    static dev.openfeature.api.Metadata of(Metadata metadata) {
        return metadata == null ? null : new MetadataV1ToV2(metadata, null);
    }

    static Metadata toV1(dev.openfeature.api.Metadata metadata) {
        if (metadata == null) {
            return null;
        }
        return metadata instanceof MetadataV1ToV2 ? ((MetadataV1ToV2) metadata).metadata : metadata::name;
    }

    @Override
    public String name() {
        return metadata == null || metadata.getName() == null ? fallbackName : metadata.getName();
    }
}
