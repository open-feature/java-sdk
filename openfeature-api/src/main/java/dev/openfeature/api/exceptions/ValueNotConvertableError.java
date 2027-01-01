package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

/**
 * The value can not be converted to a {@link dev.openfeature.api.Value}.
 */
public class ValueNotConvertableError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public ValueNotConvertableError() {
        super();
    }

    public ValueNotConvertableError(String message) {
        super(message);
    }

    public ValueNotConvertableError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public ValueNotConvertableError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.GENERAL;
    }
}
