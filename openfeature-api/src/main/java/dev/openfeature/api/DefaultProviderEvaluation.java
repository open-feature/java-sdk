package dev.openfeature.api;

import java.util.Objects;

final class DefaultProviderEvaluation<T> implements ProviderEvaluation<T> {
    private final T value;
    private final String variant;
    private final String reason;
    private final ErrorCode errorCode;
    private final String errorMessage;
    private final ImmutableMetadata flagMetadata;

    DefaultProviderEvaluation(ProviderEvaluation.Builder<T> builder) {
        this.value = builder.value;
        this.variant = builder.variant;
        this.reason = builder.reason;
        this.errorCode = builder.errorCode;
        this.errorMessage = builder.errorMessage;
        this.flagMetadata = builder.flagMetadata == null ? ImmutableMetadata.EMPTY : builder.flagMetadata;
    }

    @Override
    public T value() {
        return value;
    }

    @Override
    public String variant() {
        return variant;
    }

    @Override
    public String reason() {
        return reason;
    }

    @Override
    public ErrorCode errorCode() {
        return errorCode;
    }

    @Override
    public String errorMessage() {
        return errorMessage;
    }

    @Override
    public ImmutableMetadata flagMetadata() {
        return flagMetadata;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultProviderEvaluation)) {
            return false;
        }
        DefaultProviderEvaluation<?> that = (DefaultProviderEvaluation<?>) o;
        return Objects.equals(value, that.value)
                && Objects.equals(variant, that.variant)
                && Objects.equals(reason, that.reason)
                && errorCode == that.errorCode
                && Objects.equals(errorMessage, that.errorMessage)
                && Objects.equals(flagMetadata, that.flagMetadata);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, variant, reason, errorCode, errorMessage, flagMetadata);
    }

    @Override
    public String toString() {
        return "ProviderEvaluation{value=" + value
                + ", variant=" + variant
                + ", reason=" + reason
                + ", errorCode=" + errorCode
                + ", errorMessage=" + errorMessage
                + ", flagMetadata=" + flagMetadata
                + "}";
    }
}
