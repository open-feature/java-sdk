package dev.openfeature.sdk;

/**
 * The error codes of the specification.
 *
 * @deprecated Use {@link dev.openfeature.api.ErrorCode}.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
public enum ErrorCode {
    PROVIDER_NOT_READY,
    FLAG_NOT_FOUND,
    PARSE_ERROR,
    TYPE_MISMATCH,
    TARGETING_KEY_MISSING,
    INVALID_CONTEXT,
    GENERAL,
    PROVIDER_FATAL
}
