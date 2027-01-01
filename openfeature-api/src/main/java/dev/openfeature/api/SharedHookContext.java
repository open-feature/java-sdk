package dev.openfeature.api;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * What the hooks of one evaluation share. Public until the SDK has its own {@link HookContext}.
 */
@Getter
@EqualsAndHashCode
public class SharedHookContext<T> {

    private final String flagKey;
    private final FlagValueType type;
    private final ClientMetadata clientMetadata;
    private final Metadata providerMetadata;
    private final T defaultValue;

    /**
     * Creates the shared part.
     */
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
        return new HookContext<>(this, evaluationContext, hookData);
    }
}
