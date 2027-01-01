package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

/**
 * The provider requires a targeting key and one was not provided in the evaluation context.
 */
public class TargetingKeyMissingError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public TargetingKeyMissingError() {
        super();
    }

    public TargetingKeyMissingError(String message) {
        super(message);
    }

    public TargetingKeyMissingError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public TargetingKeyMissingError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.TARGETING_KEY_MISSING;
    }
}
