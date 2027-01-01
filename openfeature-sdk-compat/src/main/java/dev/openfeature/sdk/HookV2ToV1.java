package dev.openfeature.sdk;

import java.util.Map;
import java.util.Optional;

/**
 * Shows a hook that was added through the 2.0 API to 1.x code.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class HookV2ToV1 implements Hook<Object> {

    private static final String CONTEXT_KEY = HookV2ToV1.class.getName() + ".context";

    private final dev.openfeature.api.Hook hook;

    private HookV2ToV1(dev.openfeature.api.Hook hook) {
        this.hook = hook;
    }

    static Hook of(dev.openfeature.api.Hook hook) {
        return hook instanceof HookV1ToV2 ? ((HookV1ToV2) hook).original() : new HookV2ToV1(hook);
    }

    dev.openfeature.api.Hook original() {
        return hook;
    }

    @Override
    public Optional<EvaluationContext> before(HookContext<Object> ctx, Map<String, Object> hints) {
        Optional<dev.openfeature.api.EvaluationContext> result = ToV1.call(() -> hook.before(contextToV2(ctx), hints));
        return result == null ? Optional.empty() : result.map(ContextV2ToV1::of);
    }

    @Override
    public void after(HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
        ToV1.call(() -> {
            hook.after(contextToV2(ctx), ToV2.of(details), hints);
            return null;
        });
    }

    @Override
    public void error(HookContext<Object> ctx, Exception error, Map<String, Object> hints) {
        Exception converted = error instanceof dev.openfeature.sdk.exceptions.OpenFeatureError
                ? ToV2.of((dev.openfeature.sdk.exceptions.OpenFeatureError) error)
                : error;
        hook.error(contextToV2(ctx), converted, hints);
    }

    @Override
    public void finallyAfter(
            HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
        hook.finallyAfter(contextToV2(ctx), ToV2.of(details), hints);
    }

    @Override
    public boolean supportsFlagValueType(FlagValueType flagValueType) {
        return hook.supportsFlagValueType(ToV2.of(flagValueType));
    }

    private static dev.openfeature.api.HookContext contextToV2(HookContext<Object> ctx) {
        HookData data = ctx.getHookData();
        Object context = data == null ? null : data.get(CONTEXT_KEY);
        if (context == null) {
            ClientMetadata clientMetadata = ctx.getClientMetadata();
            context = dev.openfeature.api.HookContext.builder()
                    .flagKey(ctx.getFlagKey())
                    .type(ToV2.of(ctx.getType()))
                    .defaultValue(ToV2.flagValue(ctx.getDefaultValue()))
                    .ctx(ContextV1ToV2.of(ctx.getCtx()))
                    .clientMetadata(clientMetadata == null ? null : clientMetadata::getDomain)
                    .providerMetadata(MetadataV1ToV2.of(ctx.getProviderMetadata()))
                    .hookData(dev.openfeature.api.HookData.create())
                    .build();
            if (data != null) {
                data.set(CONTEXT_KEY, context);
            }
        }
        return (dev.openfeature.api.HookContext) context;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof HookV2ToV1 && hook.equals(((HookV2ToV1) o).hook);
    }

    @Override
    public int hashCode() {
        return hook.hashCode();
    }

    @Override
    public String toString() {
        return hook.toString();
    }
}
