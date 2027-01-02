package dev.openfeature.sdk;

import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.stream.Collectors;

/**
 * Runs a 1.x provider in the 2.0 engine. In 2.0 a provider reports the outcome of its initialization itself, for 1.x
 * providers this class does it.
 */
final class ProviderV1ToV2 extends dev.openfeature.api.EventProvider {

    // the engine recognizes some providers by identity, so a provider has one adapter for as long as it is in use
    private static final List<WeakReference<ProviderV1ToV2>> ADAPTERS = new ArrayList<>();

    private final FeatureProvider provider;

    // events that wait until the initialization has ended, null if events go to the engine at once
    private Queue<Runnable> heldBack;
    private dev.openfeature.api.ProviderEvent lastState;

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
        return MetadataV1ToV2.of(provider);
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
            emitFailure(e, e.getErrorCode());
            throw ToV2.of(e);
        } catch (Exception e) {
            emitFailure(e, ErrorCode.GENERAL);
            throw e;
        }
        synchronized (this) {
            if (lastState == dev.openfeature.api.ProviderEvent.PROVIDER_ERROR
                    || lastState == dev.openfeature.api.ProviderEvent.PROVIDER_STALE) {
                // 1.23.0 sends READY here too and overwrites the state. 2.0 has no event that leaves the state alone,
                // and with READY the gherkin scenarios for the provider status ERROR and STALE fail now and then
                return;
            }
            holdBackEvents();
        }
        emitProviderReady(dev.openfeature.api.ProviderEventDetails.builder().build());
        releaseEvents();
    }

    private void emitFailure(Exception failure, ErrorCode errorCode) {
        holdBackEvents();
        emitProviderError(dev.openfeature.api.ProviderEventDetails.builder()
                .message(failure.getMessage())
                .errorCode(ToV2.of(errorCode == null ? ErrorCode.GENERAL : errorCode))
                .build());
        releaseEvents();
    }

    /**
     * Keeps events of the provider until {@link #releaseEvents()}. 1.x does that while it waits for the initialization,
     * so the event for its outcome comes first.
     */
    synchronized void holdBackEvents() {
        if (heldBack == null) {
            heldBack = new ArrayDeque<>();
        }
    }

    /**
     * Passes on the events that were held back, and from then on every event at once.
     */
    void releaseEvents() {
        while (true) {
            Runnable next;
            synchronized (this) {
                next = heldBack == null ? null : heldBack.poll();
                if (next == null) {
                    heldBack = null;
                    return;
                }
            }
            // not under the lock, the engine may ask the provider for its name
            next.run();
        }
    }

    /**
     * Passes on an event of the 1.x provider.
     */
    dev.openfeature.api.Awaitable emitFromProvider(
            dev.openfeature.api.ProviderEvent event, dev.openfeature.api.ProviderEventDetails details) {
        synchronized (this) {
            if (heldBack != null) {
                heldBack.add(() -> emit(event, details));
                return dev.openfeature.api.Awaitable.FINISHED;
            }
            if (event != dev.openfeature.api.ProviderEvent.PROVIDER_CONFIGURATION_CHANGED) {
                lastState = event;
            }
        }
        dev.openfeature.api.Awaitable emission = emit(event, details);
        if (emission == dev.openfeature.api.Awaitable.FINISHED) {
            // not in use, nobody saw the event
            synchronized (this) {
                lastState = null;
            }
        }
        return emission;
    }

    @Override
    public boolean isDomainScoped() {
        return provider.isDomainScoped();
    }

    @Override
    public void shutdown() {
        synchronized (this) {
            lastState = null;
        }
        provider.shutdown();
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
