package dev.openfeature.api;

/**
 * Metadata specific to an OpenFeature {@code Client}.
 */
public interface ClientMetadata {

    /**
     * The domain the client is bound to, or {@code null}.
     */
    String domain();
}
