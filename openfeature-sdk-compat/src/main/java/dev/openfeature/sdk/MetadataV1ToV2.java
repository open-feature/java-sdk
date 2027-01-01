package dev.openfeature.sdk;

/**
 * Carries the metadata of a 1.x provider through the 2.0 engine, so that 1.x code gets back the same object. Some
 * providers return their own subtypes.
 */
final class MetadataV1ToV2 implements dev.openfeature.api.Metadata {
    private final Metadata metadata;

    private MetadataV1ToV2(Metadata metadata) {
        this.metadata = metadata;
    }

    static dev.openfeature.api.Metadata of(Metadata metadata) {
        return metadata == null ? null : new MetadataV1ToV2(metadata);
    }

    static Metadata toV1(dev.openfeature.api.Metadata metadata) {
        if (metadata == null) {
            return null;
        }
        return metadata instanceof MetadataV1ToV2 ? ((MetadataV1ToV2) metadata).metadata : metadata::name;
    }

    @Override
    public String name() {
        return metadata.getName();
    }
}
