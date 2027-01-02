package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

@SuppressWarnings("checkstyle:MissingJavadocType")
public abstract class OpenFeatureError extends RuntimeException {
    private static final long serialVersionUID = 1L;

    protected OpenFeatureError() {
        super();
    }

    protected OpenFeatureError(String message) {
        super(message);
    }

    protected OpenFeatureError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    protected OpenFeatureError(String message, Throwable cause) {
        super(message, cause);
    }

    public abstract ErrorCode getErrorCode();
}
