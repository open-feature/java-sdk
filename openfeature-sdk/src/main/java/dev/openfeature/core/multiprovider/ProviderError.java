package dev.openfeature.core.multiprovider;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.exceptions.OpenFeatureError;
import java.util.List;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;
import lombok.experimental.Accessors;

/**
 * Represents an error from a single provider during multi-provider evaluation.
 *
 * <p>Captures the provider name, error code, error message, and optionally the original exception
 * that occurred during flag evaluation. This allows callers to inspect per-provider error details
 * when a multi-provider strategy exhausts all providers without a successful result.
 */
@Value
@Accessors(fluent = true)
@Builder
@AllArgsConstructor
public class ProviderError {
    String providerName;
    ErrorCode errorCode;
    String errorMessage;
    Exception exception;

    /**
     * Create a ProviderError from an error-coded {@code ProviderEvaluation} result.
     *
     * @param providerName the name of the provider that returned the error
     * @param errorCode    the error code from the evaluation result
     * @param errorMessage the error message from the evaluation result (may be {@code null})
     * @return a new ProviderError
     */
    public static ProviderError fromResult(String providerName, ErrorCode errorCode, String errorMessage) {
        return new ProviderError(providerName, errorCode, errorMessage, null);
    }

    /**
     * Create a ProviderError from a thrown exception.
     *
     * @param providerName the name of the provider that threw the exception
     * @param exception    the exception that was thrown
     * @return a new ProviderError
     */
    public static ProviderError fromException(String providerName, Exception exception) {
        ErrorCode code = ErrorCode.GENERAL;
        if (exception instanceof OpenFeatureError) {
            code = ((OpenFeatureError) exception).getErrorCode();
        }
        return new ProviderError(providerName, code, exception.getMessage(), exception);
    }

    /**
     * Build an aggregate error message from a list of provider errors.
     *
     * @param baseMessage the base message to use (e.g. "No provider successfully responded")
     * @param errors      the list of per-provider errors
     * @return an aggregate message including per-provider details
     */
    public static String buildAggregateMessage(String baseMessage, List<ProviderError> errors) {
        String details = errors.stream().map(ProviderError::toString).collect(Collectors.joining(", "));
        return baseMessage + ". Provider errors: [" + details + "]";
    }

    @Override
    public String toString() {
        return providerName + ": " + errorCode + " (" + (errorMessage != null ? errorMessage : "unknown") + ")";
    }
}
