package dev.openfeature.api;

/**
 * Indicates the state of the provider.
 */
public enum ProviderState {
    READY,
    NOT_READY,
    ERROR,
    STALE,
    FATAL
}
