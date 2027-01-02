package dev.openfeature.sdk.compat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.openfeature.api.Client;
import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EventDetails;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.ImmutableContext;
import dev.openfeature.api.ImmutableStructure;
import dev.openfeature.api.ImmutableTrackingEventDetails;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.Value;
import dev.openfeature.sdk.ProviderEventDetails;
import dev.openfeature.sdk.exceptions.FatalError;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * A provider written against 1.x, used by an application that evaluates through the 2.0 API.
 */
class LegacyProviderSingeltonTest {

    private final dev.openfeature.sdk.OpenFeatureAPI legacyApi = dev.openfeature.sdk.OpenFeatureAPI.getInstance();
    private final OpenFeatureAPI api = OpenFeatureAPI.getInstance();
    private final Client client = api.getClient("legacy");
    private final RecordingProvider provider = new RecordingProvider();

    @AfterEach
    void reset() {
        api.shutdown();
    }

    @Test
    void resolvesAllTypes() {
        legacyApi.setProviderAndWait("legacy", provider);

        assertResolved(client.getBooleanDetails("flag", false), true);
        assertResolved(client.getStringDetails("flag", "default"), "value");
        assertResolved(client.getIntegerDetails("flag", 1), 42);
        assertResolved(client.getLongDetails("flag", 1L), Long.MAX_VALUE);
        assertResolved(client.getDoubleDetails("flag", 1.0), 0.5);

        Value object = client.getObjectValue("flag", new Value());
        List<Value> list = object.asStructure().getValue("list").asList();
        assertThat(list.get(0).asInteger()).isEqualTo(1);
        assertThat(list.get(1).asString()).isEqualTo("two");
        assertThat(list.get(2).asStructure().getValue("three").asLong()).isEqualTo(3L);
    }

    private static void assertResolved(FlagEvaluationDetails<?> details, Object value) {
        assertThat(details.value()).isEqualTo(value);
        assertThat(details.flagKey()).isEqualTo("flag");
        assertThat(details.variant()).isEqualTo("on");
        assertThat(details.reason()).isEqualTo("TARGETING_MATCH");
        assertThat(details.errorCode()).isNull();
        assertThat(details.flagMetadata().asUnmodifiableMap())
                .isEqualTo(Map.of("string", "s", "integer", 1, "long", 2L, "float", 3f, "double", 4d, "boolean", true));
    }

    @Test
    void getsTheWholeContext() {
        Instant now = Instant.now();
        api.setEvaluationContext(new ImmutableContext(Map.of("global", new Value(1), "overridden", new Value("api"))));
        legacyApi.setProviderAndWait("legacy", provider);
        client.setEvaluationContext(new ImmutableContext(Map.of("overridden", new Value("client"))));
        client.getBooleanValue(
                "flag",
                false,
                new ImmutableContext(
                        "user",
                        Map.of(
                                "instant", new Value(now),
                                "list", new Value(List.of(new Value(2.5), new Value(true))),
                                "nested", new Value(new ImmutableStructure(Map.of("long", new Value(3L)))))));

        assertThat(provider.initDomain).isEqualTo("legacy");
        assertThat(provider.initContext.getValue("global").asInteger()).isEqualTo(1);
        assertThat(provider.evaluationContext.getTargetingKey()).isEqualTo("user");
        assertThat(provider.evaluationContext.asObjectMap())
                .isEqualTo(Map.of(
                        "targetingKey",
                        "user",
                        "global",
                        1,
                        "overridden",
                        "client",
                        "instant",
                        now,
                        "list",
                        List.of(2.5, true),
                        "nested",
                        Map.of("long", 3L)));
        assertThat(provider.evaluationContext
                        .getValue("nested")
                        .asStructure()
                        .getValue("long")
                        .asLong())
                .isEqualTo(3L);
    }

    @Test
    void reportsErrorsWithTheirCode() {
        legacyApi.setProviderAndWait("legacy", provider);

        FlagEvaluationDetails<String> thrown = client.getStringDetails("throws", "default");
        assertThat(thrown.value()).isEqualTo("default");
        assertThat(thrown.errorCode()).isEqualTo(ErrorCode.FLAG_NOT_FOUND);
        assertThat(thrown.errorMessage()).isEqualTo("no such flag");

        FlagEvaluationDetails<Value> returned = client.getObjectDetails("returns-error", new Value("default"));
        assertThat(returned.value()).isEqualTo(new Value("default"));
        assertThat(returned.errorCode()).isEqualTo(ErrorCode.TARGETING_KEY_MISSING);
        assertThat(returned.errorMessage()).isEqualTo("who is it?");
    }

    @Test
    void reportsFailedInitialization() {
        provider.failure = new FatalError("wrong key");

        assertThatThrownBy(() -> legacyApi.setProviderAndWait("legacy", provider))
                .isSameAs(provider.failure);
        assertThat(client.getProviderState()).isEqualTo(ProviderState.FATAL);
        assertThat(client.getBooleanDetails("flag", false).errorCode()).isEqualTo(ErrorCode.PROVIDER_FATAL);
    }

    @Test
    void emitsEvents() {
        Queue<EventDetails> changes = new ConcurrentLinkedQueue<>();
        Queue<dev.openfeature.sdk.EventDetails> legacyChanges = new ConcurrentLinkedQueue<>();
        client.onProviderConfigurationChanged(changes::add);
        legacyApi.getClient("legacy").onProviderConfigurationChanged(legacyChanges::add);

        // the provider emits from within initialize
        legacyApi.setProviderAndWait("legacy", provider);
        await().until(() -> changes.size() == 1 && legacyChanges.size() == 1);
        assertThat(changes.remove().message()).isEqualTo("from initialize");
        assertThat(legacyChanges.remove().getMessage()).isEqualTo("from initialize");

        provider.emitProviderConfigurationChanged(
                ProviderEventDetails.builder().flagsChanged(List.of("flag")).build());
        await().until(() -> changes.size() == 1 && legacyChanges.size() == 1);
        assertThat(changes.peek().flagsChanged()).containsExactly("flag");
        assertThat(changes.peek().domain()).isEqualTo("legacy");
        assertThat(changes.peek().providerName()).isEqualTo("recording");
        assertThat(legacyChanges.peek().getFlagsChanged()).containsExactly("flag");

        provider.emitProviderStale(ProviderEventDetails.builder().build()).await();
        assertThat(client.getProviderState()).isEqualTo(ProviderState.STALE);
        assertThat(legacyApi.getClient("legacy").getProviderState()).isEqualTo(dev.openfeature.sdk.ProviderState.STALE);
    }

    @Test
    void tracks() {
        legacyApi.setProviderAndWait("legacy", provider);

        client.track(
                "checkout",
                new ImmutableContext("user"),
                new ImmutableTrackingEventDetails(99.9, Map.of("currency", new Value("EUR"))));

        assertThat(provider.trackingContext.getTargetingKey()).isEqualTo("user");
        assertThat(provider.trackingDetails.getValue()).contains(99.9);
        assertThat(provider.trackingDetails.getValue("currency").asString()).isEqualTo("EUR");
    }

    @Test
    void isShutDown() {
        legacyApi.setProviderAndWait("legacy", provider);
        api.shutdown();
        assertThat(provider.shutdown).isTrue();
    }

    @Test
    void isTheSameObjectForLegacyCode() {
        legacyApi.setProviderAndWait("legacy", provider);

        assertThat(legacyApi.getProvider("legacy")).isSameAs(provider);
        assertThat(api.getProviderMetadata("legacy").name()).isEqualTo("recording");
    }

    @Test
    void isNamedInMessages() {
        legacyApi.setProviderAndWait("legacy", provider);
        dev.openfeature.sdk.OpenFeatureAPI other = dev.openfeature.sdk.OpenFeatureAPI.createIsolated();

        assertThatThrownBy(() -> other.setProvider(provider))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Provider recording is already registered");
    }

    @Test
    void isNamedByItsClassWithoutMetadata() {
        RecordingProvider nameless = new RecordingProvider() {
            @Override
            public dev.openfeature.sdk.Metadata getMetadata() {
                return null;
            }
        };
        legacyApi.setProviderAndWait("legacy", nameless);

        assertThat(api.getProviderMetadata("legacy").name())
                .isEqualTo(nameless.getClass().getName());
        assertThat(legacyApi.getProviderMetadata("legacy")).isNull();
    }

    @Test
    void errorWithoutCodeIsAGeneralError() {
        RecordingProvider failing = new RecordingProvider() {
            @Override
            public dev.openfeature.sdk.ProviderEvaluation<String> getStringEvaluation(
                    String key, String defaultValue, dev.openfeature.sdk.EvaluationContext ctx) {
                throw new dev.openfeature.sdk.exceptions.OpenFeatureError("broken") {
                    @Override
                    public dev.openfeature.sdk.ErrorCode getErrorCode() {
                        return null;
                    }
                };
            }
        };
        legacyApi.setProviderAndWait("legacy", failing);

        FlagEvaluationDetails<String> details = client.getStringDetails("flag", "default");
        assertThat(details.errorCode()).isEqualTo(ErrorCode.GENERAL);
        assertThat(details.errorMessage()).isEqualTo("broken");
    }

    @Test
    void thrownErrorsKeepTheirCode() {
        for (dev.openfeature.sdk.ErrorCode code : dev.openfeature.sdk.ErrorCode.values()) {
            dev.openfeature.sdk.exceptions.OpenFeatureError thrown =
                    new dev.openfeature.sdk.exceptions.OpenFeatureError("broken") {
                        @Override
                        public dev.openfeature.sdk.ErrorCode getErrorCode() {
                            return code;
                        }
                    };
            legacyApi.setProviderAndWait("legacy", new RecordingProvider() {
                @Override
                public dev.openfeature.sdk.ProviderEvaluation<String> getStringEvaluation(
                        String key, String defaultValue, dev.openfeature.sdk.EvaluationContext ctx) {
                    throw thrown;
                }
            });

            FlagEvaluationDetails<String> details = client.getStringDetails("flag", "default");
            assertThat(details.errorCode()).isEqualTo(ErrorCode.valueOf(code.name()));
            assertThat(details.errorMessage()).isEqualTo("broken");
        }
    }

    @Test
    void getsReadyFromTheLayerAndANewProviderNot() {
        Queue<String> ready = new ConcurrentLinkedQueue<>();
        legacyApi.getClient("legacy").onProviderReady(details -> ready.add("legacy"));
        api.getClient("new").onProviderReady(details -> ready.add("new"));

        // both initialize without an event for the outcome
        legacyApi.setProviderAndWait("legacy", provider);
        api.setProviderAndWait("new", new dev.openfeature.core.providers.memory.InMemoryProvider(Map.of()) {
            @Override
            public void initialize(dev.openfeature.api.EvaluationContext evaluationContext) {}
        });

        await().until(() -> !ready.isEmpty());
        assertThat(ready).containsExactly("legacy");
        assertThat(client.getProviderState()).isEqualTo(ProviderState.READY);
        assertThat(api.getClient("new").getProviderState()).isEqualTo(ProviderState.NOT_READY);
    }

    @Test
    void eventsOfInitializeComeAfterReady() {
        Queue<String> events = new ConcurrentLinkedQueue<>();
        RecordingProvider emitting = new RecordingProvider() {
            @Override
            public void initialize(dev.openfeature.sdk.EvaluationContext evaluationContext, String domain) {
                emitProviderError(ProviderEventDetails.builder().build()).await();
            }
        };
        Consumer<EventDetails> handler = details -> events.add("seen");
        client.onProviderReady(handler);
        client.onProviderError(handler);

        legacyApi.setProviderAndWait("legacy", emitting);

        // as in 1.x: READY for the normal return, then the ERROR that was emitted before
        await().until(() -> events.size() == 2);
        assertThat(client.getProviderState()).isEqualTo(ProviderState.ERROR);
    }

    @Test
    void canBeRegisteredAgain() {
        legacyApi.setProviderAndWait("legacy", provider);
        legacyApi.setProviderAndWait("other", provider);

        provider.emitProviderStale(ProviderEventDetails.builder().build()).await();

        assertThat(client.getProviderState()).isEqualTo(ProviderState.STALE);
        assertThat(api.getClient("other").getProviderState()).isEqualTo(ProviderState.STALE);
    }
}
