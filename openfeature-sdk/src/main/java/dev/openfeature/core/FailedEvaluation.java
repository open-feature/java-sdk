package dev.openfeature.core;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.Reason;
import dev.openfeature.api.exceptions.OpenFeatureError;

/**
 * Builds the {@link FlagEvaluationDetails} of evaluations that failed.
 */
final class FailedEvaluation {

    private FailedEvaluation() {}

    /**
     * Replaces the value of an evaluation the provider reported as failed.
     *
     * @param resolved     what the provider returned, with an error code
     * @param defaultValue the value to return instead
     * @param <T>          the type of the flag
     * @return the details with the default value and {@link Reason#ERROR}
     */
    static <T> FlagEvaluationDetails<T> withDefault(FlagEvaluationDetails<T> resolved, T defaultValue) {
        return resolved.toBuilder()
                .value(defaultValue)
                .reason(Reason.ERROR.toString())
                .build();
    }

    /**
     * Describes an evaluation that ended with an exception.
     *
     * @param flagKey      the key of the flag
     * @param resolved     what the provider returned, or {@code null} if it did not get that far
     * @param defaultValue the value to return
     * @param exception    the reason of the failure
     * @param <T>          the type of the flag
     * @return the details with the default value and {@link Reason#ERROR}
     */
    static <T> FlagEvaluationDetails<T> of(
            String flagKey, FlagEvaluationDetails<T> resolved, T defaultValue, Exception exception) {
        ErrorCode errorCode =
                exception instanceof OpenFeatureError ? ((OpenFeatureError) exception).getErrorCode() : null;
        if (errorCode == null) {
            // also for custom errors without a code
            errorCode = ErrorCode.GENERAL;
        }
        return build(flagKey, resolved, defaultValue, errorCode, exception.getMessage());
    }

    /**
     * Describes an evaluation that did not ask the provider, because its state rules that out.
     *
     * @param flagKey      the key of the flag
     * @param defaultValue the value to return
     * @param errorCode    the error code for the state
     * @param errorMessage the error message for the state
     * @param <T>          the type of the flag
     * @return the details with the default value and {@link Reason#ERROR}
     */
    static <T> FlagEvaluationDetails<T> withoutProvider(
            String flagKey, T defaultValue, ErrorCode errorCode, String errorMessage) {
        return build(flagKey, null, defaultValue, errorCode, errorMessage);
    }

    private static <T> FlagEvaluationDetails<T> build(
            String flagKey,
            FlagEvaluationDetails<T> resolved,
            T defaultValue,
            ErrorCode errorCode,
            String errorMessage) {
        return FlagEvaluationDetails.<T>builder()
                .flagKey(flagKey)
                .value(defaultValue)
                .variant(resolved == null ? null : resolved.variant())
                .reason(Reason.ERROR.toString())
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .flagMetadata(resolved == null ? null : resolved.flagMetadata())
                .build();
    }
}
