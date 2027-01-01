package dev.openfeature.api;

/**
 * Contains information about how the provider resolved a flag, including the
 * resolved value.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 *
 * @param <T> the type of the flag being evaluated.
 */
public interface ProviderEvaluation<T> extends BaseEvaluation<T> {

    /**
     * The metadata of the flag.
     *
     * @return the metadata, empty if there is none, never {@code null}
     */
    ImmutableMetadata flagMetadata();

    /**
     * Creates a new builder.
     *
     * @param <T> the type of the flag being evaluated
     */
    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Builder for {@link ProviderEvaluation}.
     *
     * @param <T> the type of the flag being evaluated
     */
    final class Builder<T> {
        T value;
        String variant;
        String reason;
        ErrorCode errorCode;
        String errorMessage;
        ImmutableMetadata flagMetadata;

        private Builder() {}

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
         * @return a new {@link ProviderEvaluation}
         */
        public ProviderEvaluation<T> build() {
            return new DefaultProviderEvaluation<>(this);
        }
    }
}
