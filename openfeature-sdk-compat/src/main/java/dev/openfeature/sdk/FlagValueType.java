package dev.openfeature.sdk;

/**
 * The types a flag can have.
 *
 * @deprecated Use {@link dev.openfeature.api.FlagValueType}.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
public enum FlagValueType {
    STRING,
    INTEGER,
    DOUBLE,
    OBJECT,
    BOOLEAN,
    LONG;
}
