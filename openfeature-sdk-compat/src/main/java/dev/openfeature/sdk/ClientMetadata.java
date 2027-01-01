package dev.openfeature.sdk;

/**
 * Metadata specific to an OpenFeature {@code Client}.
 *
 * @deprecated Use {@link dev.openfeature.api.ClientMetadata}.
 */
@Deprecated
public interface ClientMetadata {
    String getDomain();

    @Deprecated
    // this is here for compatibility with getName() exposed from {@link Metadata}
    default String getName() {
        return getDomain();
    }
}
