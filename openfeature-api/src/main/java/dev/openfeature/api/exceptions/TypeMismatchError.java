package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

/**
 * The type of the flag value does not match the expected type.
 */
@SuppressWarnings({"checkstyle:MissingJavadocType", "squid:S110"})
public class TypeMismatchError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public TypeMismatchError() {
        super();
    }

    public TypeMismatchError(String message) {
        super(message);
    }

    public TypeMismatchError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public TypeMismatchError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.TYPE_MISMATCH;
    }
}
