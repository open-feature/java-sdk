package dev.openfeature.sdk.exceptions;

import dev.openfeature.sdk.ErrorCode;
import lombok.Getter;
import lombok.experimental.StandardException;

/**
 * The type of the flag value does not match the expected type.
 *
 * @deprecated Use {@link dev.openfeature.api.exceptions.TypeMismatchError}.
 */
@Deprecated
@SuppressWarnings({"checkstyle:MissingJavadocType", "squid:S110"})
@StandardException
public class TypeMismatchError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    @Getter
    private final ErrorCode errorCode = ErrorCode.TYPE_MISMATCH;
}
