package dev.openfeature.sdk;

/**
 * Provider event types.
 *
 * @deprecated Use {@link dev.openfeature.api.ProviderEvent}.
 */
@Deprecated
public enum ProviderEvent {
    PROVIDER_READY,
    PROVIDER_CONFIGURATION_CHANGED,
    PROVIDER_ERROR,
    PROVIDER_STALE;
}
