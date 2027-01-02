package dev.openfeature.sdk;

/**
 * Predefined resolution reasons.
 *
 * @deprecated Use {@link dev.openfeature.api.Reason}.
 */
@Deprecated
public enum Reason {
    DISABLED,
    SPLIT,
    TARGETING_MATCH,
    DEFAULT,
    UNKNOWN,
    CACHED,
    STATIC,
    ERROR
}
