package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.function.Consumer;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoSdkApiTest {

    private final OpenFeatureAPI api = new NoSdkApi();
    private final EvaluationContext ctx = new ImmutableContext("user");
    private final FlagEvaluationOptions options =
            FlagEvaluationOptions.builder().build();

    @Test
    @DisplayName("should fail to set a provider and say what is missing")
    void failsToSetProvider() {
        FeatureProvider provider = mock(FeatureProvider.class);

        assertNoSdk(() -> api.setProvider(provider));
        assertNoSdk(() -> api.setProvider("domain", provider));
        assertNoSdk(() -> api.setProviderAndWait(provider));
        assertNoSdk(() -> api.setProviderAndWait("domain", provider));
    }

    private static void assertNoSdk(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no OpenFeature SDK is on the class path")
                .hasMessageContaining("dev.openfeature:openfeature-sdk");
    }

    @Test
    @DisplayName("should return the default value for every flag type")
    void returnsDefaults() {
        Client client = api.getClient();
        Value object = new Value("default");

        assertThat(client.getBooleanValue("flag", true)).isEqualTo(true);
        assertDefault(client.getBooleanDetails("flag", true), true);
        assertThat(client.getBooleanValue("flag", true, ctx)).isEqualTo(true);
        assertDefault(client.getBooleanDetails("flag", true, ctx), true);
        assertThat(client.getBooleanValue("flag", true, ctx, options)).isEqualTo(true);
        assertDefault(client.getBooleanDetails("flag", true, ctx, options), true);
        assertThat(client.getStringValue("flag", "default")).isEqualTo("default");
        assertDefault(client.getStringDetails("flag", "default"), "default");
        assertThat(client.getStringValue("flag", "default", ctx)).isEqualTo("default");
        assertDefault(client.getStringDetails("flag", "default", ctx), "default");
        assertThat(client.getStringValue("flag", "default", ctx, options)).isEqualTo("default");
        assertDefault(client.getStringDetails("flag", "default", ctx, options), "default");
        assertThat(client.getIntegerValue("flag", 1)).isEqualTo(1);
        assertDefault(client.getIntegerDetails("flag", 1), 1);
        assertThat(client.getIntegerValue("flag", 1, ctx)).isEqualTo(1);
        assertDefault(client.getIntegerDetails("flag", 1, ctx), 1);
        assertThat(client.getIntegerValue("flag", 1, ctx, options)).isEqualTo(1);
        assertDefault(client.getIntegerDetails("flag", 1, ctx, options), 1);
        assertThat(client.getLongValue("flag", 1L)).isEqualTo(1L);
        assertDefault(client.getLongDetails("flag", 1L), 1L);
        assertThat(client.getLongValue("flag", 1L, ctx)).isEqualTo(1L);
        assertDefault(client.getLongDetails("flag", 1L, ctx), 1L);
        assertThat(client.getLongValue("flag", 1L, ctx, options)).isEqualTo(1L);
        assertDefault(client.getLongDetails("flag", 1L, ctx, options), 1L);
        assertThat(client.getDoubleValue("flag", 1.5)).isEqualTo(1.5);
        assertDefault(client.getDoubleDetails("flag", 1.5), 1.5);
        assertThat(client.getDoubleValue("flag", 1.5, ctx)).isEqualTo(1.5);
        assertDefault(client.getDoubleDetails("flag", 1.5, ctx), 1.5);
        assertThat(client.getDoubleValue("flag", 1.5, ctx, options)).isEqualTo(1.5);
        assertDefault(client.getDoubleDetails("flag", 1.5, ctx, options), 1.5);
        assertThat(client.getObjectValue("flag", object)).isEqualTo(object);
        assertDefault(client.getObjectDetails("flag", object), object);
        assertThat(client.getObjectValue("flag", object, ctx)).isEqualTo(object);
        assertDefault(client.getObjectDetails("flag", object, ctx), object);
        assertThat(client.getObjectValue("flag", object, ctx, options)).isEqualTo(object);
        assertDefault(client.getObjectDetails("flag", object, ctx, options), object);
    }

    private static void assertDefault(FlagEvaluationDetails<?> details, Object defaultValue) {
        assertThat(details.getFlagKey()).isEqualTo("flag");
        assertThat(details.getValue()).isEqualTo(defaultValue);
        assertThat(details.getReason()).isEqualTo(Reason.ERROR.toString());
        assertThat(details.getErrorCode()).isEqualTo(ErrorCode.PROVIDER_NOT_READY);
        assertThat(details.getErrorMessage()).contains("No OpenFeature SDK");
    }

    @Test
    @DisplayName("should resolve flags to their default when asked for the provider")
    void hasProviderThatResolvesDefaults() {
        FeatureProvider provider = api.getProvider();
        Value object = new Value("default");

        assertThat(api.getProvider("domain")).isSameAs(provider);
        assertThat(api.getProviderMetadata().getName())
                .isEqualTo("No OpenFeature SDK")
                .isEqualTo(api.getProviderMetadata("domain").getName());
        assertThat(provider.getBooleanEvaluation("flag", true, ctx).getValue()).isEqualTo(true);
        assertThat(provider.getStringEvaluation("flag", "default", ctx).getValue())
                .isEqualTo("default");
        assertThat(provider.getIntegerEvaluation("flag", 1, ctx).getValue()).isEqualTo(1);
        assertThat(provider.getLongEvaluation("flag", 1L, ctx).getValue()).isEqualTo(1L);
        assertThat(provider.getDoubleEvaluation("flag", 1.5, ctx).getValue()).isEqualTo(1.5);
        assertThat(provider.getObjectEvaluation("flag", object, ctx).getValue()).isEqualTo(object);
    }

    @Test
    @DisplayName("should accept everything else and do nothing")
    @SuppressWarnings("unchecked")
    void ignoresConfiguration() {
        Hook<Object> hook = mock(Hook.class);
        Consumer<EventDetails> handler = mock(Consumer.class);
        TrackingEventDetails tracking = new ImmutableTrackingEventDetails(1);

        api.addHooks(hook);
        api.setEvaluationContext(ctx)
                .onProviderReady(handler)
                .onProviderConfigurationChanged(handler)
                .onProviderStale(handler)
                .onProviderError(handler)
                .on(ProviderEvent.PROVIDER_READY, handler)
                .removeHandler(ProviderEvent.PROVIDER_READY, handler);
        api.setTransactionContextPropagator(mock(TransactionContextPropagator.class));
        api.setTransactionContext(ctx);

        Client client = api.getClient("domain", "1")
                .addHooks(hook)
                .setEvaluationContext(ctx)
                .onProviderReady(handler)
                .onProviderConfigurationChanged(handler)
                .onProviderStale(handler)
                .onProviderError(handler)
                .on(ProviderEvent.PROVIDER_READY, handler)
                .removeHandler(ProviderEvent.PROVIDER_READY, handler);
        client.getBooleanValue("flag", true);
        client.track("event");
        client.track("event", ctx);
        client.track("event", tracking);
        client.track("event", ctx, tracking);
        api.clearHooks();
        api.shutdown();

        verifyNoInteractions(hook, handler);
        assertThat(client.getMetadata().getDomain()).isEqualTo("domain");
        assertThat(api.getClient("domain").getMetadata().getDomain()).isEqualTo("domain");
        assertThat(client.getProviderState()).isEqualTo(ProviderState.NOT_READY);
        assertThat(client.getHooks()).isEmpty();
        assertThat(client.getEvaluationContext()).isNull();
        assertThat(api.getHooks()).isEmpty();
        assertThat(api.getEvaluationContext()).isNull();
        assertThat(api.getTransactionContextPropagator().getTransactionContext().isEmpty())
                .isTrue();
    }
}
