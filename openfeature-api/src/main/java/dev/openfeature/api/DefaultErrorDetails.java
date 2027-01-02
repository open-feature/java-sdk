package dev.openfeature.api;

import java.util.Objects;
import java.util.Optional;

final class DefaultErrorDetails<T> implements ErrorDetails<T> {
    private final FlagEvaluationDetails<T> details;
    private final Exception exception;

    DefaultErrorDetails(ErrorDetails.Builder<T> builder) {
        this.details = Objects.requireNonNull(builder.details, "details");
        Objects.requireNonNull(details.errorCode(), "errorCode of the details");
        this.exception = builder.exception;
    }

    @Override
    public FlagEvaluationDetails<T> details() {
        return details;
    }

    @Override
    public Optional<Exception> exception() {
        return Optional.ofNullable(exception);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultErrorDetails)) {
            return false;
        }
        DefaultErrorDetails<?> that = (DefaultErrorDetails<?>) o;
        return details.equals(that.details) && Objects.equals(exception, that.exception);
    }

    @Override
    public int hashCode() {
        return Objects.hash(details, exception);
    }

    @Override
    public String toString() {
        return "ErrorDetails{details=" + details + ", exception=" + exception + "}";
    }
}
