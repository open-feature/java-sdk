package dev.openfeature.sdk.exceptions;

import lombok.experimental.StandardException;

/**
 * An error that is cheap to create.
 *
 * @deprecated Use {@link dev.openfeature.api.exceptions.OpenFeatureErrorWithoutStacktrace}.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
@StandardException
public abstract class OpenFeatureErrorWithoutStacktrace extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
