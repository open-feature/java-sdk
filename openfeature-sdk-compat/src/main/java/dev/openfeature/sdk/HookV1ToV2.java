package dev.openfeature.sdk;

import java.util.Map;
import java.util.Optional;

/**
 * Runs a 1.x hook in the 2.0 engine.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class HookV1ToV2 implements dev.openfeature.api.Hook<Object> {

    // the 1.x hook sees the same context in all stages, it is kept in the hook data of the engine
    private static final String CONTEXT_KEY = HookV1ToV2.class.getName() + ".context";

    private final Hook hook;

    private HookV1ToV2(Hook hook) {
        this.hook = hook;
    }

    static dev.openfeature.api.Hook of(Hook hook) {
        return hook instanceof HookV2ToV1 ? ((HookV2ToV1) hook).original() : new HookV1ToV2(hook);
    }

    Hook original() {
        return hook;
    }

    @Override
    public Optional<dev.openfeature.api.EvaluationContext> before(
            dev.openfeature.api.HookContext<Object> ctx, Map<String, Object> hints) {
        Optional<EvaluationContext> result = ToV2.call(() -> hook.before(contextToV1(ctx), hints));
        // S2789: hooks are user-implemented, 1.x tolerates null
        return result == null ? Optional.empty() : result.map(ContextV1ToV2::of);
    }

    @Override
    public void after(
            dev.openfeature.api.HookContext<Object> ctx,
            dev.openfeature.api.FlagEvaluationDetails<Object> details,
            Map<String, Object> hints) {
        ToV2.call(() -> {
            hook.after(contextToV1(ctx), ToV1.of(details), hints);
            return null;
        });
    }

    @Override
    public void error(
            dev.openfeature.api.HookContext<Object> ctx,
            dev.openfeature.api.ErrorDetails<Object> error,
            Map<String, Object> hints) {
        hook.error(contextToV1(ctx), ToV1.of(error), hints);
    }

    @Override
    public void finallyAfter(
            dev.openfeature.api.HookContext<Object> ctx,
            dev.openfeature.api.FlagEvaluationDetails<Object> details,
            Map<String, Object> hints) {
        hook.finallyAfter(contextToV1(ctx), ToV1.of(details), hints);
    }

    @Override
    public boolean supportsFlagValueType(dev.openfeature.api.FlagValueType flagValueType) {
        return hook.supportsFlagValueType(ToV1.of(flagValueType));
    }

    private static HookContext contextToV1(dev.openfeature.api.HookContext<Object> ctx) {
        HookContext context = ctx.hookData().get(CONTEXT_KEY, HookContext.class);
        if (context == null) {
            dev.openfeature.api.ClientMetadata clientMetadata = ctx.clientMetadata();
            context = new HookContext<>(
                    new SharedHookContext<>(
                            ctx.flagKey(),
                            ToV1.of(ctx.type()),
                            clientMetadata == null ? null : clientMetadata::domain,
                            MetadataV1ToV2.toV1(ctx.providerMetadata()),
                            ToV1.flagValue(ctx.defaultValue())),
                    ContextV2ToV1.of(ctx.ctx()),
                    new DefaultHookData());
            ctx.hookData().set(CONTEXT_KEY, context);
        }
        return context;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof HookV1ToV2 && hook.equals(((HookV1ToV2) o).hook);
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
