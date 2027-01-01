package dev.openfeature.api;

import java.util.Objects;

final class DefaultHookContext<T> implements HookContext<T> {
    private final String flagKey;
    private final FlagValueType type;
    private final T defaultValue;
    private final EvaluationContext ctx;
    private final ClientMetadata clientMetadata;
    private final Metadata providerMetadata;
    private final HookData hookData;

    DefaultHookContext(
            String flagKey,
            FlagValueType type,
            T defaultValue,
            EvaluationContext ctx,
            ClientMetadata clientMetadata,
            Metadata providerMetadata,
            HookData hookData) {
        this.flagKey = Objects.requireNonNull(flagKey, "flagKey");
        this.type = Objects.requireNonNull(type, "type");
        this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
        this.ctx = Objects.requireNonNull(ctx, "ctx");
        this.clientMetadata = clientMetadata;
        this.providerMetadata = providerMetadata;
        this.hookData = hookData;
    }

    @Override
    public String getFlagKey() {
        return flagKey;
    }

    @Override
    public FlagValueType getType() {
        return type;
    }

    @Override
    public T getDefaultValue() {
        return defaultValue;
    }

    @Override
    public EvaluationContext getCtx() {
        return ctx;
    }

    @Override
    public ClientMetadata getClientMetadata() {
        return clientMetadata;
    }

    @Override
    public Metadata getProviderMetadata() {
        return providerMetadata;
    }

    @Override
    public HookData getHookData() {
        return hookData;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultHookContext)) {
            return false;
        }
        DefaultHookContext<?> that = (DefaultHookContext<?>) o;
        return flagKey.equals(that.flagKey)
                && type == that.type
                && defaultValue.equals(that.defaultValue)
                && ctx.equals(that.ctx)
                && Objects.equals(clientMetadata, that.clientMetadata)
                && Objects.equals(providerMetadata, that.providerMetadata)
                && Objects.equals(hookData, that.hookData);
    }

    @Override
    public int hashCode() {
        return Objects.hash(flagKey, type, defaultValue, ctx, clientMetadata, providerMetadata, hookData);
    }

    @Override
    public String toString() {
        return "HookContext{flagKey=" + flagKey
                + ", type=" + type
                + ", defaultValue=" + defaultValue
                + ", ctx=" + ctx
                + ", clientMetadata=" + clientMetadata
                + ", providerMetadata=" + providerMetadata
                + ", hookData=" + hookData
                + "}";
    }
}
