package dev.openfeature.api;

import java.util.Optional;

/**
 * What went wrong in an evaluation, as error hooks get it. The evaluation details always describe the error; an
 * exception is there only if one was thrown.
 *
 * <p>Two instances built by {@link #builder()} are equal if their details and their exceptions are equal, and have the
 * same hash code then. An instance of another implementation is never equal to them.
 *
 * @param <T> the type of the flag being evaluated.
 */
public interface ErrorDetails<T> {

    /**
     * The outcome of the evaluation: the details the caller gets, with the default value. A hook of a provider inside
     * a multi-provider gets the outcome of that provider, the caller may get a value from another one.
     *
     * @return the details, never {@code null}
     */
    FlagEvaluationDetails<T> details();

    /**
     * The exception thrown by the provider or by a {@code before} or {@code after} hook.
     *
     * @return the thrown object itself, or empty if the error was reported without an exception: the provider returned
     *     an error code, or the SDK did not ask it because it is not ready or failed for good
     */
    Optional<Exception> exception();

    /**
     * The error code of the {@link #details()}, never {@code null}.
     */
    default ErrorCode errorCode() {
        return details().errorCode();
    }

    /**
     * The error message of the {@link #details()}, or {@code null}.
     */
    default String errorMessage() {
        return details().errorMessage();
    }

    /**
     * Creates a new builder. The SDK passes error details to hooks, others need this for tests of hooks.
     *
     * @param <T> the type of the flag being evaluated
     */
    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Builder for {@link ErrorDetails}. The evaluation details are required and need an error code.
     *
     * @param <T> the type of the flag being evaluated
     */
    final class Builder<T> {
        FlagEvaluationDetails<T> details;
        Exception exception;

        private Builder() {}

        public Builder<T> details(FlagEvaluationDetails<T> details) {
            this.details = details;
            return this;
        }

        public Builder<T> exception(Exception exception) {
            this.exception = exception;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link ErrorDetails}
         * @throws NullPointerException if the evaluation details or their error code are missing
         */
        public ErrorDetails<T> build() {
            return new DefaultErrorDetails<>(this);
        }
    }
}
