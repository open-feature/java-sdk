package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

@SuppressWarnings("checkstyle:MissingJavadocType")
public class GeneralError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public GeneralError() {
        super();
    }

    public GeneralError(String message) {
        super(message);
    }

    public GeneralError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public GeneralError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.GENERAL;
    }
}
