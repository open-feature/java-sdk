package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

/**
 * The evaluation context does not meet provider requirements.
 */
public class InvalidContextError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public InvalidContextError() {
        super();
    }

    public InvalidContextError(String message) {
        super(message);
    }

    public InvalidContextError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public InvalidContextError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.INVALID_CONTEXT;
    }
}
