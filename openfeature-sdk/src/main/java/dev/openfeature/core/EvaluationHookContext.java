package dev.openfeature.core;

import dev.openfeature.api.ClientMetadata;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FlagValueType;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.HookData;
import dev.openfeature.api.Metadata;
import lombok.ToString;

/**
 * The {@link HookContext} of one hook in one evaluation. Everything but the hook data is shared between the hooks of
 * the evaluation.
 */
@ToString
final class EvaluationHookContext<T> implements HookContext<T> {
    private final SharedHookContext<T> sharedContext;
    private final EvaluationContext ctx;
    private final HookData hookData;

    EvaluationHookContext(SharedHookContext<T> sharedContext, EvaluationContext ctx, HookData hookData) {
        this.sharedContext = sharedContext;
        this.ctx = ctx;
        this.hookData = hookData;
    }

    @Override
    public String flagKey() {
        return sharedContext.getFlagKey();
    }

    @Override
    public FlagValueType type() {
        return sharedContext.getType();
    }

    @Override
    public T defaultValue() {
        return sharedContext.getDefaultValue();
    }

    @Override
    public EvaluationContext ctx() {
        return ctx;
    }

    @Override
    public ClientMetadata clientMetadata() {
        return sharedContext.getClientMetadata();
    }

    @Override
    public Metadata providerMetadata() {
        return sharedContext.getProviderMetadata();
    }

    @Override
    public HookData hookData() {
        return hookData;
    }
}
