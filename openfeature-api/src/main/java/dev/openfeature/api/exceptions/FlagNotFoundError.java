package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

@SuppressWarnings({"checkstyle:MissingJavadocType", "squid:S110"})
public class FlagNotFoundError extends OpenFeatureErrorWithoutStacktrace {
    private static final long serialVersionUID = 1L;

    public FlagNotFoundError() {
        super();
    }

    public FlagNotFoundError(String message) {
        super(message);
    }

    public FlagNotFoundError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public FlagNotFoundError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.FLAG_NOT_FOUND;
    }
}
