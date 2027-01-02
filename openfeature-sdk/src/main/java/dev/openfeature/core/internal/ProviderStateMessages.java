package dev.openfeature.core.internal;

/**
 * Error messages of evaluations that fail because of the state of the provider. The 1.x compatibility layer needs
 * them to tell these errors from those a provider returns with the same code.
 */
public final class ProviderStateMessages {
    public static final String NOT_READY = "Provider not yet initialized";
    public static final String FATAL = "Provider is in an irrecoverable error state";

    private ProviderStateMessages() {}
}
