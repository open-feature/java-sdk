package dev.openfeature.sdk;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

/**
 * Runs a single provider's own hooks around one evaluation, delegating to the 2.0 engine so a
 * child provider's hooks behave the same as when the provider is used standalone.
 *
 * <p><b>Internal.</b> Public only so {@link dev.openfeature.sdk.multiprovider.MultiProvider} can
 * reach it across packages. Not part
 * of the public API; may change or be removed without notice.
 *
 * @hidden
 * @deprecated Part of the 1.x SDK without a successor in 2.0.
 */
@Deprecated
public final class MultiProviderHookExecutor {

    private final dev.openfeature.core.MultiProviderHookExecutor hookExecutor =
            new dev.openfeature.core.MultiProviderHookExecutor();

    /**
     * Runs {@code provider}'s hooks around the evaluation performed by {@code providerFunction}.
     */
    public <T> ProviderEvaluation<T> execute(
            FeatureProvider provider,
            String key,
            T defaultValue,
            FlagValueType type,
            EvaluationContext context,
            ClientMetadata clientMetadata,
            Map<String, Object> hints,
            BiFunction<FeatureProvider, EvaluationContext, ProviderEvaluation<T>> providerFunction) {

        AtomicReference<ProviderEvaluation<T>> result = new AtomicReference<>();
        ToV1.call(() -> hookExecutor.execute(
                ProviderV1ToV2.of(provider),
                key,
                ToV2.flagValue(defaultValue),
                ToV2.of(type),
                ContextV1ToV2.of(context),
                clientMetadata == null ? null : clientMetadata::getDomain,
                hints,
                (ignored, evaluationContext) -> ToV2.call(() -> {
                    result.set(providerFunction.apply(provider, ContextV2ToV1.of(evaluationContext)));
                    return ToV2.of(result.get());
                })));
        // the original, it may be a subtype
        return result.get();
    }
}
