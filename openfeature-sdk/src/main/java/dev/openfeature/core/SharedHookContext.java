package dev.openfeature.core;

import dev.openfeature.api.ClientMetadata;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FlagValueType;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.HookData;
import dev.openfeature.api.Metadata;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@EqualsAndHashCode
class SharedHookContext<T> {

    private final String flagKey;
    private final FlagValueType type;
    private final ClientMetadata clientMetadata;
    private final Metadata providerMetadata;
    private final T defaultValue;

    public SharedHookContext(
            String flagKey,
            FlagValueType type,
            ClientMetadata clientMetadata,
            Metadata providerMetadata,
            T defaultValue) {
        this.flagKey = flagKey;
        this.type = type;
        this.clientMetadata = clientMetadata;
        this.providerMetadata = providerMetadata;
        this.defaultValue = defaultValue;
    }

    public HookContext<T> hookContextFor(EvaluationContext evaluationContext, HookData hookData) {
        return new EvaluationHookContext<>(this, evaluationContext, hookData);
    }
}
