package dev.openfeature.sdk;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * OpenFeature Client implementation.
 * You should not instantiate this or reference this class.
 * Use the dev.openfeature.sdk.Client interface instead.
 *
 * @see Client
 * @deprecated // TODO: eventually we will make this non-public. See issue #872
 */
@SuppressWarnings("rawtypes")
@Deprecated
public class OpenFeatureClient implements Client {

    private final dev.openfeature.api.Client engine;

    @Getter
    private final String domain;

    @Getter
    private final String version;

    private final ClientMetadata clientMetadata;

    /**
     * Deprecated public constructor. Use OpenFeature.API.getClient() instead.
     *
     * @param openFeatureAPI Backing global singleton
     * @param domain         An identifier which logically binds clients with
     *                       providers (used by observability tools).
     * @param version        Version of the client (used by observability tools).
     * @deprecated Do not use this constructor. It's for internal use only.
     *         Clients created using it will not run event handlers.
     *         Use the OpenFeatureAPI's getClient factory method instead.
     */
    @Deprecated() // TODO: eventually we will make this non-public. See issue #872
    public OpenFeatureClient(OpenFeatureAPI openFeatureAPI, String domain, String version) {
        // a mock of the API has no engine, and applications use one in their tests
        var api = openFeatureAPI.engine == null
                ? dev.openfeature.api.OpenFeatureAPI.createIsolated()
                : openFeatureAPI.engine;
        this.engine = api.getClient(domain, version);
        this.domain = domain;
        this.version = version;
        this.clientMetadata = this::getDomain;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProviderState getProviderState() {
        return ToV1.of(engine.getProviderState());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void track(String trackingEventName) {
        engine.track(trackingEventName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void track(String trackingEventName, EvaluationContext context) {
        engine.track(trackingEventName, ContextV1ToV2.of(context));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void track(String trackingEventName, TrackingEventDetails details) {
        engine.track(trackingEventName, ToV2.of(details));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void track(String trackingEventName, EvaluationContext context, TrackingEventDetails details) {
        engine.track(trackingEventName, ContextV1ToV2.of(context), ToV2.of(details));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureClient addHooks(Hook... hooks) {
        for (Hook hook : hooks) {
            engine.addHooks(HookV1ToV2.of(hook));
        }
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Hook> getHooks() {
        return engine.getHooks().stream().map(HookV2ToV1::of).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OpenFeatureClient setEvaluationContext(EvaluationContext evaluationContext) {
        engine.setEvaluationContext(ContextV1ToV2.of(evaluationContext));
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EvaluationContext getEvaluationContext() {
        return ContextV2ToV1.of(engine.getEvaluationContext());
    }

    private static dev.openfeature.api.FlagEvaluationOptions toV2(FlagEvaluationOptions options) {
        return options == null
                ? null
                : dev.openfeature.api.FlagEvaluationOptions.builder()
                        .hooks(options.getHooks().stream().map(HookV1ToV2::of).collect(Collectors.toList()))
                        .hookHints(options.getHookHints())
                        .build();
    }

    @Override
    public Boolean getBooleanValue(String key, Boolean defaultValue) {
        return getBooleanDetails(key, defaultValue).getValue();
    }

    @Override
    public Boolean getBooleanValue(String key, Boolean defaultValue, EvaluationContext ctx) {
        return getBooleanDetails(key, defaultValue, ctx).getValue();
    }

    @Override
    public Boolean getBooleanValue(
            String key, Boolean defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return getBooleanDetails(key, defaultValue, ctx, options).getValue();
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(String key, Boolean defaultValue) {
        return getBooleanDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(String key, Boolean defaultValue, EvaluationContext ctx) {
        return getBooleanDetails(key, defaultValue, ctx, FlagEvaluationOptions.EMPTY);
    }

    @Override
    public FlagEvaluationDetails<Boolean> getBooleanDetails(
            String key, Boolean defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<Boolean, Boolean>of(
                engine.getBooleanDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public String getStringValue(String key, String defaultValue) {
        return getStringDetails(key, defaultValue).getValue();
    }

    @Override
    public String getStringValue(String key, String defaultValue, EvaluationContext ctx) {
        return getStringDetails(key, defaultValue, ctx).getValue();
    }

    @Override
    public String getStringValue(
            String key, String defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return getStringDetails(key, defaultValue, ctx, options).getValue();
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(String key, String defaultValue) {
        return getStringDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(String key, String defaultValue, EvaluationContext ctx) {
        return getStringDetails(key, defaultValue, ctx, FlagEvaluationOptions.EMPTY);
    }

    @Override
    public FlagEvaluationDetails<String> getStringDetails(
            String key, String defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<String, String>of(
                engine.getStringDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public Integer getIntegerValue(String key, Integer defaultValue) {
        return getIntegerDetails(key, defaultValue).getValue();
    }

    @Override
    public Integer getIntegerValue(String key, Integer defaultValue, EvaluationContext ctx) {
        return getIntegerDetails(key, defaultValue, ctx).getValue();
    }

    @Override
    public Integer getIntegerValue(
            String key, Integer defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return getIntegerDetails(key, defaultValue, ctx, options).getValue();
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(String key, Integer defaultValue) {
        return getIntegerDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(String key, Integer defaultValue, EvaluationContext ctx) {
        return getIntegerDetails(key, defaultValue, ctx, FlagEvaluationOptions.EMPTY);
    }

    @Override
    public FlagEvaluationDetails<Integer> getIntegerDetails(
            String key, Integer defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<Integer, Integer>of(
                engine.getIntegerDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public Long getLongValue(String key, Long defaultValue) {
        return getLongDetails(key, defaultValue).getValue();
    }

    @Override
    public Long getLongValue(String key, Long defaultValue, EvaluationContext ctx) {
        return getLongDetails(key, defaultValue, ctx).getValue();
    }

    @Override
    public Long getLongValue(String key, Long defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return getLongDetails(key, defaultValue, ctx, options).getValue();
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(String key, Long defaultValue) {
        return getLongDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(String key, Long defaultValue, EvaluationContext ctx) {
        return getLongDetails(key, defaultValue, ctx, FlagEvaluationOptions.EMPTY);
    }

    @Override
    public FlagEvaluationDetails<Long> getLongDetails(
            String key, Long defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<Long, Long>of(engine.getLongDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public Double getDoubleValue(String key, Double defaultValue) {
        return getDoubleValue(key, defaultValue, null);
    }

    @Override
    public Double getDoubleValue(String key, Double defaultValue, EvaluationContext ctx) {
        return getDoubleValue(key, defaultValue, ctx, null);
    }

    @Override
    public Double getDoubleValue(
            String key, Double defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<Double, Double>of(engine.getDoubleDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)))
                .getValue();
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(String key, Double defaultValue) {
        return getDoubleDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(String key, Double defaultValue, EvaluationContext ctx) {
        return getDoubleDetails(key, defaultValue, ctx, null);
    }

    @Override
    public FlagEvaluationDetails<Double> getDoubleDetails(
            String key, Double defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<Double, Double>of(
                engine.getDoubleDetails(key, defaultValue, ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue) {
        return getObjectDetails(key, defaultValue).getValue();
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue, EvaluationContext ctx) {
        return getObjectDetails(key, defaultValue, ctx).getValue();
    }

    @Override
    public Value getObjectValue(String key, Value defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return getObjectDetails(key, defaultValue, ctx, options).getValue();
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(String key, Value defaultValue) {
        return getObjectDetails(key, defaultValue, null);
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(String key, Value defaultValue, EvaluationContext ctx) {
        return getObjectDetails(key, defaultValue, ctx, FlagEvaluationOptions.EMPTY);
    }

    @Override
    public FlagEvaluationDetails<Value> getObjectDetails(
            String key, Value defaultValue, EvaluationContext ctx, FlagEvaluationOptions options) {
        return ToV1.<dev.openfeature.api.Value, Value>of(
                engine.getObjectDetails(key, ToV2.of(defaultValue), ContextV1ToV2.of(ctx), toV2(options)));
    }

    @Override
    public ClientMetadata getMetadata() {
        return clientMetadata;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client onProviderReady(Consumer<EventDetails> handler) {
        return on(ProviderEvent.PROVIDER_READY, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client onProviderConfigurationChanged(Consumer<EventDetails> handler) {
        return on(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client onProviderError(Consumer<EventDetails> handler) {
        return on(ProviderEvent.PROVIDER_ERROR, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client onProviderStale(Consumer<EventDetails> handler) {
        return on(ProviderEvent.PROVIDER_STALE, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client on(ProviderEvent event, Consumer<EventDetails> handler) {
        engine.on(ToV2.of(event), new HandlerV1ToV2(handler));
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Client removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        engine.removeHandler(ToV2.of(event), new HandlerV1ToV2(handler));
        return this;
    }
}
