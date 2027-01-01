package dev.openfeature.api;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * A client without an SDK: every evaluation returns the default value and says why.
 */
final class NoSdkClient implements Client {
    private final ClientMetadata metadata;

    NoSdkClient(String domain) {
        this.metadata = () -> domain;
    }

    private static <T> FlagEvaluationDetails<T> defaultOf(String key, T defaultValue) {
        return FlagEvaluationDetails.<T>builder()
                .flagKey(key)
                .value(defaultValue)
                .reason(Reason.ERROR.toString())
                .errorCode(ErrorCode.PROVIDER_NOT_READY)
                .errorMessage("No OpenFeature SDK on the class path")
                .build();
    }

    @Override
    public ClientMetadata getMetadata() {
        return metadata;
    }

    @Override
    public EvaluationContext getEvaluationContext() {
        return null;
    }

    @Override
    public Client setEvaluationContext(EvaluationContext ctx) {
        return this;
    }

    @Override
    public Client addHooks(Hook... hooks) {
        return this;
    }

    @Override
    public List<Hook> getHooks() {
        return Collections.emptyList();
    }

    @Override
    public ProviderState getProviderState() {
        return ProviderState.NOT_READY;
    }

    @Override
    public void track(String trackingEventName) {}

    @Override
    public void track(String trackingEventName, EvaluationContext context) {}

    @Override
    public void track(String trackingEventName, TrackingEventDetails details) {}

    @Override
    public void track(String trackingEventName, EvaluationContext context, TrackingEventDetails details) {}

    @Override
    public Client onProviderReady(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Client onProviderConfigurationChanged(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Client onProviderStale(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Client onProviderError(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Client on(ProviderEvent event, Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Client removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public Boolean getBooleanValue(String key, Boolean defaultValue) {
        return defaultValue;
    }

    @Override
    public Boolean getBooleanValue(String key, Boolean defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public Boolean getBooleanValue(
            String key, Boolean defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(String key, Boolean defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(String key, Boolean defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(
            String key, Boolean defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public String getStringValue(String key, String defaultValue) {
        return defaultValue;
    }

    @Override
    public String getStringValue(String key, String defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public String getStringValue(
            String key, String defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(String key, String defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(String key, String defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(
            String key, String defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public Integer getIntegerValue(String key, Integer defaultValue) {
        return defaultValue;
    }

    @Override
    public Integer getIntegerValue(String key, Integer defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public Integer getIntegerValue(
            String key, Integer defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(String key, Integer defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(String key, Integer defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(
            String key, Integer defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public Long getLongValue(String key, Long defaultValue) {
        return defaultValue;
    }

    @Override
    public Long getLongValue(String key, Long defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public Long getLongValue(String key, Long defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(String key, Long defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(String key, Long defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(
            String key, Long defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public Double getDoubleValue(String key, Double defaultValue) {
        return defaultValue;
    }

    @Override
    public Double getDoubleValue(String key, Double defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public Double getDoubleValue(
            String key, Double defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(String key, Double defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(String key, Double defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(
            String key, Double defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue) {
        return defaultValue;
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue, EvaluationContext ctx) {
        return defaultValue;
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultValue;
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(String key, Value defaultValue) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(String key, Value defaultValue, EvaluationContext ctx) {
        return defaultOf(key, defaultValue);
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(
            String key, Value defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return defaultOf(key, defaultValue);
    }
}
