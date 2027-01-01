package dev.openfeature.api;

/**
 * Information about the evaluation a {@link Hook} runs for.
 *
 * <p>The SDK creates it and passes it to the hooks. {@link #builder()} is there for tests of hooks.
 *
 * <p>Two contexts built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. Nothing is promised about the equality with other implementations.
 *
 * @param <T> the type for the flag being evaluated
 */
public interface HookContext<T> {

    /**
     * The key of the flag.
     */
    String getFlagKey();

    /**
     * The type of the flag.
     */
    FlagValueType getType();

    /**
     * The value the caller falls back to, {@code null} if the caller passed {@code null}.
     */
    T getDefaultValue();

    /**
     * The evaluation context, including what the {@code before} hooks that already ran added to it.
     */
    EvaluationContext getCtx();

    /**
     * Information on the client that evaluates, or {@code null}.
     */
    ClientMetadata getClientMetadata();

    /**
     * Information on the provider, or {@code null}.
     */
    Metadata getProviderMetadata();

    /**
     * The data this hook keeps between the stages of one evaluation.
     */
    HookData getHookData();

    /**
     * Creates a new builder.
     *
     * @param <T> the type for the flag being evaluated
     * @return a new builder
     */
    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Builder for {@link HookContext}. Flag key, type, default value and evaluation context are required.
     *
     * @param <T> the type for the flag being evaluated
     */
    final class Builder<T> {
        private String flagKey;
        private FlagValueType type;
        private T defaultValue;
        private EvaluationContext ctx;
        private ClientMetadata clientMetadata;
        private Metadata providerMetadata;
        private HookData hookData;

        private Builder() {}

        public Builder<T> flagKey(String flagKey) {
            this.flagKey = flagKey;
            return this;
        }

        public Builder<T> type(FlagValueType type) {
            this.type = type;
            return this;
        }

        public Builder<T> defaultValue(T defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public Builder<T> ctx(EvaluationContext ctx) {
            this.ctx = ctx;
            return this;
        }

        public Builder<T> clientMetadata(ClientMetadata clientMetadata) {
            this.clientMetadata = clientMetadata;
            return this;
        }

        public Builder<T> providerMetadata(Metadata providerMetadata) {
            this.providerMetadata = providerMetadata;
            return this;
        }

        public Builder<T> hookData(HookData hookData) {
            this.hookData = hookData;
            return this;
        }

        /**
         * Builds the context.
         *
         * @return a new {@link HookContext}
         * @throws NullPointerException if a required value is missing
         */
        public HookContext<T> build() {
            return new DefaultHookContext<>(
                    flagKey, type, defaultValue, ctx, clientMetadata, providerMetadata, hookData);
        }
    }
}
