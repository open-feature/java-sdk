package dev.openfeature.sdk;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Shows a provider that was set through the 2.0 API to 1.x code.
 */
final class ProviderV2ToV1 implements FeatureProvider {
    private static final NoOpProvider NO_OP_PROVIDER = new NoOpProvider();

    private final dev.openfeature.api.FeatureProvider provider;

    private ProviderV2ToV1(dev.openfeature.api.FeatureProvider provider) {
        this.provider = provider;
    }

    static FeatureProvider of(dev.openfeature.api.FeatureProvider provider) {
        if (provider instanceof ProviderV1ToV2) {
            return ((ProviderV1ToV2) provider).original();
        }
        // what the engine starts with has a class of its own in 1.x
        return provider instanceof dev.openfeature.core.NoOpProvider ? NO_OP_PROVIDER : new ProviderV2ToV1(provider);
    }

    dev.openfeature.api.FeatureProvider original() {
        return provider;
    }

    @Override
    public Metadata getMetadata() {
        return MetadataV1ToV2.toV1(provider.getMetadata());
    }

    @Override
    public List<Hook> getProviderHooks() {
        return provider.getProviderHooks().stream().map(HookV2ToV1::of).collect(Collectors.toList());
    }

    @Override
    public void initialize(EvaluationContext evaluationContext) throws Exception {
        initialize(evaluationContext, null);
    }

    @Override
    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        try {
            provider.initialize(ContextV1ToV2.of(evaluationContext), domain);
        } catch (dev.openfeature.api.exceptions.OpenFeatureError e) {
            throw ToV1.of(e);
        }
    }

    @Override
    public boolean isDomainScoped() {
        return provider.isDomainScoped();
    }

    @Override
    public void shutdown() {
        provider.shutdown();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ProviderState getState() {
        return ToV1.of(provider.getState());
    }

    @Override
    public void track(String eventName, EvaluationContext context, TrackingEventDetails details) {
        provider.track(eventName, ContextV1ToV2.of(context), ToV2.of(details));
    }

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        return ToV1.call(() -> ToV1.of(provider.getBooleanEvaluation(key, defaultValue, ContextV1ToV2.of(ctx))));
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        return ToV1.call(() -> ToV1.of(provider.getStringEvaluation(key, defaultValue, ContextV1ToV2.of(ctx))));
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        return ToV1.call(() -> ToV1.of(provider.getIntegerEvaluation(key, defaultValue, ContextV1ToV2.of(ctx))));
    }

    @Override
    public ProviderEvaluation<Long> getLongEvaluation(String key, Long defaultValue, EvaluationContext ctx) {
        return ToV1.call(() -> ToV1.of(provider.getLongEvaluation(key, defaultValue, ContextV1ToV2.of(ctx))));
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        return ToV1.call(() -> ToV1.of(provider.getDoubleEvaluation(key, defaultValue, ContextV1ToV2.of(ctx))));
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        return ToV1.call(
                () -> ToV1.of(provider.getObjectEvaluation(key, ToV2.of(defaultValue), ContextV1ToV2.of(ctx))));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ProviderV2ToV1 && provider.equals(((ProviderV2ToV1) o).provider);
    }

    @Override
    public int hashCode() {
        return provider.hashCode();
    }

    @Override
    public String toString() {
        return provider.toString();
    }
}
