package dev.openfeature.api;

/**
 * Contains information about how a flag was evaluated, including the
 * resolved value.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 *
 * @param <T> the type of the flag being evaluated.
 */
public interface FlagEvaluationDetails<T> extends BaseEvaluation<T> {

    /**
     * The key of the flag.
     */
    String flagKey();

    /**
     * The metadata of the flag.
     *
     * @return the metadata, empty if there is none, never {@code null}
     */
    ImmutableMetadata flagMetadata();

    /**
     * Generate detail payload from the provider response.
     *
     * @param providerEval provider response
     * @param flagKey      key for the flag being evaluated
     * @param <T>          type of flag being returned
     * @return detail payload
     */
    static <T> FlagEvaluationDetails<T> from(ProviderEvaluation<T> providerEval, String flagKey) {
        return FlagEvaluationDetails.<T>builder()
                .flagKey(flagKey)
                .value(providerEval.value())
                .variant(providerEval.variant())
                .reason(providerEval.reason())
                .errorCode(providerEval.errorCode())
                .errorMessage(providerEval.errorMessage())
                .flagMetadata(providerEval.flagMetadata())
                .build();
    }

    /**
     * Creates a builder that starts with the values of this instance.
     */
    default Builder<T> toBuilder() {
        return FlagEvaluationDetails.<T>builder()
                .flagKey(flagKey())
                .value(value())
                .variant(variant())
                .reason(reason())
                .errorCode(errorCode())
                .errorMessage(errorMessage())
                .flagMetadata(flagMetadata());
    }

    /**
     * Creates a new builder.
     *
     * @param <T> the type of the flag being evaluated
     */
    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Builder for {@link FlagEvaluationDetails}.
     *
     * @param <T> the type of the flag being evaluated
     */
    final class Builder<T> {
        String flagKey;
        T value;
        String variant;
        String reason;
        ErrorCode errorCode;
        String errorMessage;
        ImmutableMetadata flagMetadata;

        private Builder() {}

        public Builder<T> flagKey(String flagKey) {
            this.flagKey = flagKey;
            return this;
        }

        public Builder<T> value(T value) {
            this.value = value;
            return this;
        }

        public Builder<T> variant(String variant) {
            this.variant = variant;
            return this;
        }

        public Builder<T> reason(String reason) {
            this.reason = reason;
            return this;
        }

        public Builder<T> errorCode(ErrorCode errorCode) {
            this.errorCode = errorCode;
            return this;
        }

        public Builder<T> errorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
            return this;
        }

        public Builder<T> flagMetadata(ImmutableMetadata flagMetadata) {
            this.flagMetadata = flagMetadata;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link FlagEvaluationDetails}
         */
        public FlagEvaluationDetails<T> build() {
            return new DefaultFlagEvaluationDetails<>(this);
        }
    }
}
