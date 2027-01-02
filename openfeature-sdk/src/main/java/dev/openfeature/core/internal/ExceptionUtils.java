package dev.openfeature.core.internal;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.exceptions.FlagNotFoundError;
import dev.openfeature.api.exceptions.GeneralError;
import dev.openfeature.api.exceptions.InvalidContextError;
import dev.openfeature.api.exceptions.OpenFeatureError;
import dev.openfeature.api.exceptions.ParseError;
import dev.openfeature.api.exceptions.ProviderNotReadyError;
import dev.openfeature.api.exceptions.TargetingKeyMissingError;
import dev.openfeature.api.exceptions.TypeMismatchError;

@SuppressWarnings("checkstyle:MissingJavadocType")
public final class ExceptionUtils {

    private ExceptionUtils() {}

    /**
     * Creates an Error for the specific error code.
     *
     * @param errorCode    the ErrorCode to use
     * @param errorMessage the error message to include in the returned error
     * @return the specific OpenFeatureError for the errorCode
     */
    public static OpenFeatureError instantiateErrorByErrorCode(ErrorCode errorCode, String errorMessage) {
        switch (errorCode) {
            case FLAG_NOT_FOUND:
                return new FlagNotFoundError(errorMessage);
            case PARSE_ERROR:
                return new ParseError(errorMessage);
            case TYPE_MISMATCH:
                return new TypeMismatchError(errorMessage);
            case TARGETING_KEY_MISSING:
                return new TargetingKeyMissingError(errorMessage);
            case INVALID_CONTEXT:
                return new InvalidContextError(errorMessage);
            case PROVIDER_NOT_READY:
                return new ProviderNotReadyError(errorMessage);
            default:
                return new GeneralError(errorMessage);
        }
    }
}
