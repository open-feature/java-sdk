package dev.openfeature.sdk.exceptions;

import dev.openfeature.sdk.ErrorCode;
import lombok.experimental.StandardException;

/**
 * An error with an error code.
 *
 * @deprecated Use {@link dev.openfeature.api.exceptions.OpenFeatureError}.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
@StandardException
public abstract class OpenFeatureError extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public abstract ErrorCode getErrorCode();
}
