package dev.openfeature.api;

/**
 * This is a common interface between the evaluation results that providers return and what is given to the end users.
 *
 * @param <T> The type of flag being evaluated.
 */
public interface BaseEvaluation<T> {
    /**
     * Returns the resolved value of the evaluation.
     *
     * @return {T} the resolve value
     */
    T value();

    /**
     * Returns an identifier for this value, if applicable.
     *
     * @return {String} value identifier
     */
    String variant();

    /**
     * Describes how we came to the value that we're returning.
     *
     * @return {Reason}
     */
    String reason();

    /**
     * The error code, if applicable. Should only be set when the Reason is ERROR.
     *
     * @return {ErrorCode}
     */
    ErrorCode errorCode();

    /**
     * The error message (usually from exception.message()), if applicable.
     * Should only be set when the Reason is ERROR.
     *
     * @return {String}
     */
    String errorMessage();
}
