package dev.openfeature.core.multiprovider;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.ImmutableMetadata;
import dev.openfeature.api.ProviderEvaluation;
import java.util.List;

/**
 * A {@link ProviderEvaluation} subtype returned by multi-provider strategies that carries
 * per-provider error details.
 *
 * <p>This type can represent both successful and failed evaluations. When a strategy exhausts
 * all providers without a successful result, the per-provider errors describe why each provider
 * failed. Custom strategies may also use this type for successful results to surface information
 * about providers that were skipped or failed before the successful one.
 *
 * <p>Usage:
 * <pre>{@code
 * ProviderEvaluation<String> result = strategy.evaluate(...);
 * if (result instanceof MultiProviderEvaluation<String> multiResult) {
 *     for (ProviderError error : multiResult.providerErrors()) {
 *         log.warn("Provider {} failed: {} - {}",
 *             error.getProviderName(), error.getErrorCode(), error.getErrorMessage());
 *     }
 * }
 * }</pre>
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 *
 * @param <T> the type of the flag being evaluated
 */
public interface MultiProviderEvaluation<T> extends ProviderEvaluation<T> {

    /**
     * Per-provider error details.
     *
     * <p>Each entry describes why a specific provider failed during multi-provider evaluation.
     *
     * @return the errors, empty if there are none
     */
    List<ProviderError> providerErrors();

    /**
     * Creates a new builder.
     *
     * @param <T> the type of the flag being evaluated
     */
    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Builder for {@link MultiProviderEvaluation}.
     *
     * @param <T> the type of the flag being evaluated
     */
    final class Builder<T> {
        private final ProviderEvaluation.Builder<T> evaluation = ProviderEvaluation.builder();
        private List<ProviderError> providerErrors = List.of();

        private Builder() {}

        public Builder<T> value(T value) {
            evaluation.value(value);
            return this;
        }

        public Builder<T> variant(String variant) {
            evaluation.variant(variant);
            return this;
        }

        public Builder<T> reason(String reason) {
            evaluation.reason(reason);
            return this;
        }

        public Builder<T> errorCode(ErrorCode errorCode) {
            evaluation.errorCode(errorCode);
            return this;
        }

        public Builder<T> errorMessage(String errorMessage) {
            evaluation.errorMessage(errorMessage);
            return this;
        }

        public Builder<T> flagMetadata(ImmutableMetadata flagMetadata) {
            evaluation.flagMetadata(flagMetadata);
            return this;
        }

        public Builder<T> providerErrors(List<ProviderError> providerErrors) {
            this.providerErrors = providerErrors;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link MultiProviderEvaluation}
         */
        public MultiProviderEvaluation<T> build() {
            return new DefaultMultiProviderEvaluation<>(evaluation.build(), providerErrors);
        }
    }
}
