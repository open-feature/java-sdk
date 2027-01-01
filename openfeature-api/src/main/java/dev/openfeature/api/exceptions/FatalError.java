package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

@SuppressWarnings("checkstyle:MissingJavadocType")
public class FatalError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public FatalError() {
        super();
    }

    public FatalError(String message) {
        super(message);
    }

    public FatalError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public FatalError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.PROVIDER_FATAL;
    }
}
