package dev.openfeature.api;

import java.util.Objects;

final class DefaultFlagEvaluationDetails<T> implements FlagEvaluationDetails<T> {
    private final String flagKey;
    private final T value;
    private final String variant;
    private final String reason;
    private final ErrorCode errorCode;
    private final String errorMessage;
    private final ImmutableMetadata flagMetadata;

    DefaultFlagEvaluationDetails(FlagEvaluationDetails.Builder<T> builder) {
        this.flagKey = builder.flagKey;
        this.value = builder.value;
        this.variant = builder.variant;
        this.reason = builder.reason;
        this.errorCode = builder.errorCode;
        this.errorMessage = builder.errorMessage;
        this.flagMetadata = builder.flagMetadata == null ? ImmutableMetadata.EMPTY : builder.flagMetadata;
    }

    @Override
    public String flagKey() {
        return flagKey;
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
        if (!(o instanceof DefaultFlagEvaluationDetails)) {
            return false;
        }
        DefaultFlagEvaluationDetails<?> that = (DefaultFlagEvaluationDetails<?>) o;
        return Objects.equals(flagKey, that.flagKey)
                && Objects.equals(value, that.value)
                && Objects.equals(variant, that.variant)
                && Objects.equals(reason, that.reason)
                && errorCode == that.errorCode
                && Objects.equals(errorMessage, that.errorMessage)
                && Objects.equals(flagMetadata, that.flagMetadata);
    }

    @Override
    public int hashCode() {
        return Objects.hash(flagKey, value, variant, reason, errorCode, errorMessage, flagMetadata);
    }

    @Override
    public String toString() {
        return "FlagEvaluationDetails{flagKey=" + flagKey
                + ", value=" + value
                + ", variant=" + variant
                + ", reason=" + reason
                + ", errorCode=" + errorCode
                + ", errorMessage=" + errorMessage
                + ", flagMetadata=" + flagMetadata
                + "}";
    }
}
