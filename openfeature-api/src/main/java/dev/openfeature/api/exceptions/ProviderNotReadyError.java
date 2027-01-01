package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

@SuppressWarnings({"checkstyle:MissingJavadocType", "squid:S110"})
public class ProviderNotReadyError extends OpenFeatureErrorWithoutStacktrace {
    private static final long serialVersionUID = 1L;

    public ProviderNotReadyError() {
        super();
    }

    public ProviderNotReadyError(String message) {
        super(message);
    }

    public ProviderNotReadyError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public ProviderNotReadyError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.PROVIDER_NOT_READY;
    }
}
