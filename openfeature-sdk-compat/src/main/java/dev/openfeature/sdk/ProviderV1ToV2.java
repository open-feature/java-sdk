package dev.openfeature.sdk;

import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Runs a 1.x provider in the 2.0 engine.
 */
final class ProviderV1ToV2 extends dev.openfeature.api.EventProvider {

    // the engine recognizes some providers by identity, so a provider has one adapter for as long as it is in use
    private static final List<WeakReference<ProviderV1ToV2>> ADAPTERS = new ArrayList<>();

    private final FeatureProvider provider;

    private ProviderV1ToV2(FeatureProvider provider) {
        this.provider = provider;
    }

    static dev.openfeature.api.FeatureProvider of(FeatureProvider provider) {
        if (provider == null) {
            return null;
        }
        if (provider instanceof ProviderV2ToV1) {
            return ((ProviderV2ToV1) provider).original();
        }
        synchronized (ADAPTERS) {
            for (Iterator<WeakReference<ProviderV1ToV2>> it = ADAPTERS.iterator(); it.hasNext(); ) {
                ProviderV1ToV2 adapter = it.next().get();
                if (adapter == null) {
                    it.remove();
                } else if (adapter.provider == provider) {
                    return adapter;
                }
            }
            ProviderV1ToV2 adapter = new ProviderV1ToV2(provider);
            ADAPTERS.add(new WeakReference<>(adapter));
            if (provider instanceof EventProvider) {
                ((EventProvider) provider).setEngineProvider(adapter);
            }
            return adapter;
        }
    }

    FeatureProvider original() {
        return provider;
    }

    @Override
    public dev.openfeature.api.Metadata getMetadata() {
        return MetadataV1ToV2.of(provider.getMetadata());
    }

    @Override
    public List<dev.openfeature.api.Hook> getProviderHooks() {
        List<Hook> hooks = provider.getProviderHooks();
        return hooks == null ? null : hooks.stream().map(HookV1ToV2::of).collect(Collectors.toList());
    }

    @Override
    public void initialize(dev.openfeature.api.EvaluationContext evaluationContext) throws Exception {
        initialize(evaluationContext, null);
    }

    @Override
    public void initialize(dev.openfeature.api.EvaluationContext evaluationContext, String domain) throws Exception {
        try {
            provider.initialize(ContextV2ToV1.of(evaluationContext), domain);
        } catch (OpenFeatureError e) {
            throw ToV2.of(e);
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
    public dev.openfeature.api.ProviderState getState() {
        return ToV2.of(provider.getState());
    }

    @Override
    public void track(
            String eventName,
            dev.openfeature.api.EvaluationContext context,
            dev.openfeature.api.TrackingEventDetails details) {
        provider.track(eventName, ContextV2ToV1.of(context), ToV1.of(details));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<Boolean> getBooleanEvaluation(
            String key, Boolean defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(() -> ToV2.of(provider.getBooleanEvaluation(key, defaultValue, ContextV2ToV1.of(ctx))));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<String> getStringEvaluation(
            String key, String defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(() -> ToV2.of(provider.getStringEvaluation(key, defaultValue, ContextV2ToV1.of(ctx))));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<Integer> getIntegerEvaluation(
            String key, Integer defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(() -> ToV2.of(provider.getIntegerEvaluation(key, defaultValue, ContextV2ToV1.of(ctx))));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<Long> getLongEvaluation(
            String key, Long defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(() -> ToV2.of(provider.getLongEvaluation(key, defaultValue, ContextV2ToV1.of(ctx))));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<Double> getDoubleEvaluation(
            String key, Double defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(() -> ToV2.of(provider.getDoubleEvaluation(key, defaultValue, ContextV2ToV1.of(ctx))));
    }

    @Override
    public dev.openfeature.api.ProviderEvaluation<dev.openfeature.api.Value> getObjectEvaluation(
            String key, dev.openfeature.api.Value defaultValue, dev.openfeature.api.EvaluationContext ctx) {
        return ToV2.call(
                () -> ToV2.of(provider.getObjectEvaluation(key, ToV1.of(defaultValue), ContextV2ToV1.of(ctx))));
    }

    // the engine treats equal providers as the same one, so it has to see the equality of the 1.x provider
    @Override
    public boolean equals(Object o) {
        return o instanceof ProviderV1ToV2 && Objects.equals(provider, ((ProviderV1ToV2) o).provider);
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
