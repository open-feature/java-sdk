package dev.openfeature.sdk.compat;

import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.EventProvider;
import dev.openfeature.sdk.ImmutableMetadata;
import dev.openfeature.sdk.Metadata;
import dev.openfeature.sdk.ProviderEvaluation;
import dev.openfeature.sdk.ProviderEventDetails;
import dev.openfeature.sdk.Reason;
import dev.openfeature.sdk.Structure;
import dev.openfeature.sdk.TrackingEventDetails;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.exceptions.FlagNotFoundError;
import java.util.List;
import java.util.Map;

/**
 * A provider as somebody would have written it against 1.x. Emits an event while it initializes.
 */
class RecordingProvider extends EventProvider {
    static final FlagNotFoundError NOT_FOUND = new FlagNotFoundError("no such flag");

    Exception failure;
    EvaluationContext initContext;
    String initDomain;
    EvaluationContext evaluationContext;
    EvaluationContext trackingContext;
    TrackingEventDetails trackingDetails;
    boolean shutdown;

    @Override
    public Metadata getMetadata() {
        return () -> "recording";
    }

    @Override
    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        initContext = evaluationContext;
        initDomain = domain;
        emitProviderConfigurationChanged(
                ProviderEventDetails.builder().message("from initialize").build());
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public void shutdown() {
        shutdown = true;
        super.shutdown();
    }

    private <T> ProviderEvaluation<T> resolve(String key, T value, T defaultValue, EvaluationContext ctx) {
        evaluationContext = ctx;
        switch (key) {
            case "throws":
                throw NOT_FOUND;
            case "returns-error":
                return ProviderEvaluation.<T>builder()
                        .value(defaultValue)
                        .errorCode(ErrorCode.TARGETING_KEY_MISSING)
                        .errorMessage("who is it?")
                        .build();
            default:
                return ProviderEvaluation.<T>builder()
                        .value(value)
                        .variant("on")
                        .reason(Reason.TARGETING_MATCH.toString())
                        .flagMetadata(ImmutableMetadata.builder()
                                .addString("string", "s")
                                .addInteger("integer", 1)
                                .addLong("long", 2L)
                                .addFloat("float", 3f)
                                .addDouble("double", 4d)
                                .addBoolean("boolean", true)
                                .build())
                        .build();
        }
    }

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        return resolve(key, true, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        return resolve(key, "value", defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        return resolve(key, 42, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Long> getLongEvaluation(String key, Long defaultValue, EvaluationContext ctx) {
        return resolve(key, Long.MAX_VALUE, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        return resolve(key, 0.5, defaultValue, ctx);
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        Structure object = Structure.mapToStructure(Map.of("list", List.of(1, "two", Map.of("three", 3L))));
        return resolve(key, new Value(object), defaultValue, ctx);
    }

    @Override
    public void track(String eventName, EvaluationContext context, TrackingEventDetails details) {
        trackingContext = context;
        trackingDetails = details;
    }
}
