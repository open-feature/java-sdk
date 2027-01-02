package dev.openfeature.sdk.compat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.openfeature.api.ErrorDetails;
import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.core.ThreadLocalTransactionContextPropagator;
import dev.openfeature.core.providers.memory.Flag;
import dev.openfeature.core.providers.memory.InMemoryProvider;
import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.FlagValueType;
import dev.openfeature.sdk.HookData;
import dev.openfeature.sdk.ImmutableContext;
import dev.openfeature.sdk.ImmutableTrackingEventDetails;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.exceptions.ExceptionUtils;
import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.exceptions.FlagNotFoundError;
import dev.openfeature.sdk.exceptions.ProviderNotReadyError;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The 1.x API and the 2.0 API are two views of the same state.
 */
class SharedStateSingeltonTest {

    private final dev.openfeature.sdk.OpenFeatureAPI legacyApi = dev.openfeature.sdk.OpenFeatureAPI.getInstance();
    private final OpenFeatureAPI api = OpenFeatureAPI.getInstance();
    private final Client legacyClient = legacyApi.getClient();
    private final InMemoryProvider provider = new InMemoryProvider(Map.of(
            "boolean", flag(true),
            "string", flag("value"),
            "integer", flag(42),
            "long", flag(43L),
            "double", flag(0.5),
            "object", flag(dev.openfeature.api.Value.objectToValue(Map.of("key", List.of(1, 2))))));

    private static Flag<Object> flag(Object value) {
        return Flag.builder().variant("on", value).defaultVariant("on").build();
    }

    @AfterEach
    void reset() {
        api.shutdown();
    }

    @Test
    void legacyClientUsesTheNewProvider() {
        api.setProviderAndWait(provider);

        assertThat(legacyClient.getProviderState()).isEqualTo(ProviderState.READY);
        assertThat(legacyClient.getBooleanValue("boolean", false)).isTrue();
        assertThat(legacyClient.getStringValue("string", "")).isEqualTo("value");
        assertThat(legacyClient.getIntegerValue("integer", 0)).isEqualTo(42);
        assertThat(legacyClient.getLongValue("long", 0L)).isEqualTo(43L);
        assertThat(legacyClient.getDoubleValue("double", 0.0)).isEqualTo(0.5);
        assertThat(legacyClient
                        .getObjectValue("object", new Value())
                        .asStructure()
                        .asObjectMap())
                .isEqualTo(Map.of("key", List.of(1, 2)));
        assertThat(legacyClient.getBooleanDetails("missing", false).getErrorCode())
                .isEqualTo(ErrorCode.FLAG_NOT_FOUND);
    }

    @Test
    void legacyCodeCanUseTheNewProviderDirectly() throws Exception {
        api.setProviderAndWait(provider);
        FeatureProvider seen = legacyApi.getProvider();
        EvaluationContext ctx = new ImmutableContext("user");

        assertThat(seen.getMetadata().getName()).isEqualTo("InMemoryProvider");
        assertThat(seen).isEqualTo(legacyApi.getProvider()).hasSameHashCodeAs(legacyApi.getProvider());
        assertThat(seen.getProviderHooks()).isEmpty();
        assertThat(seen.isDomainScoped()).isFalse();
        seen.initialize(ctx);
        assertThat(seen.getBooleanEvaluation("boolean", false, ctx).getValue()).isTrue();
        assertThat(seen.getStringEvaluation("string", "", ctx).getValue()).isEqualTo("value");
        assertThat(seen.getIntegerEvaluation("integer", 0, ctx).getValue()).isEqualTo(42);
        assertThat(seen.getLongEvaluation("long", 0L, ctx).getValue()).isEqualTo(43L);
        assertThat(seen.getDoubleEvaluation("double", 0.0, ctx).getValue()).isEqualTo(0.5);
        assertThat(seen.getObjectEvaluation("object", new Value(), ctx)
                        .getValue()
                        .isStructure())
                .isTrue();
        assertThatThrownBy(() -> seen.getBooleanEvaluation("missing", false, ctx))
                .isInstanceOf(FlagNotFoundError.class);
        seen.track("event", ctx, new ImmutableTrackingEventDetails(1));

        // setting what was read is no change
        legacyApi.setProviderAndWait("domain", seen);
        assertThat(api.getProvider("domain")).isSameAs(provider);
    }

    @Test
    void contextIsShared() {
        MutableContext legacyContext = new MutableContext("user");
        legacyApi.setEvaluationContext(legacyContext);
        legacyContext.add("later", 1);

        assertThat(legacyApi.getEvaluationContext()).isSameAs(legacyContext);
        assertThat(api.getEvaluationContext().getTargetingKey()).isEqualTo("user");
        assertThat(api.getEvaluationContext().getValue("later").asInteger()).isEqualTo(1);

        dev.openfeature.api.MutableContext context = new dev.openfeature.api.MutableContext("other");
        api.setEvaluationContext(context);
        context.add("later", "x");

        assertThat(api.getEvaluationContext()).isSameAs(context);
        assertThat(legacyApi.getEvaluationContext().getTargetingKey()).isEqualTo("other");
        assertThat(legacyApi.getEvaluationContext().getValue("later").asString())
                .isEqualTo("x");
        assertThat(legacyApi.getEvaluationContext()).isEqualTo(new MutableContext("other").add("later", "x"));
    }

    @Test
    void transactionContextIsShared() {
        var propagator = new ThreadLocalTransactionContextPropagator();
        api.setTransactionContextPropagator(propagator);

        legacyApi.setTransactionContext(new ImmutableContext("user"));

        assertThat(propagator.getTransactionContext().getTargetingKey()).isEqualTo("user");
        var seen = legacyApi.getTransactionContextPropagator();
        assertThat(seen.getTransactionContext().getTargetingKey()).isEqualTo("user");
        seen.setTransactionContext(new ImmutableContext("other"));
        legacyApi.setTransactionContextPropagator(seen);
        assertThat(api.getTransactionContextPropagator()).isSameAs(propagator);
        assertThat(propagator.getTransactionContext().getTargetingKey()).isEqualTo("other");
    }

    /** Records its stages and keeps hook data, as a 1.x hook. */
    private static class LegacyHook implements dev.openfeature.sdk.Hook<Object> {
        final List<String> stages = new ArrayList<>();
        dev.openfeature.sdk.HookContext<Object> context;
        HookData data;
        Exception error;
        Object value;

        @Override
        public Optional<EvaluationContext> before(
                dev.openfeature.sdk.HookContext<Object> ctx, Map<String, Object> hints) {
            stages.add("before " + hints.get("hint"));
            context = ctx;
            data = ctx.getHookData();
            data.set("key", "kept");
            return Optional.of(new ImmutableContext("from-hook"));
        }

        @Override
        public void after(
                dev.openfeature.sdk.HookContext<Object> ctx,
                FlagEvaluationDetails<Object> details,
                Map<String, Object> hints) {
            stages.add("after " + ctx.getHookData().get("key"));
            value = details.getValue();
        }

        @Override
        public void error(dev.openfeature.sdk.HookContext<Object> ctx, Exception error, Map<String, Object> hints) {
            stages.add("error");
            this.error = error;
        }

        @Override
        public void finallyAfter(
                dev.openfeature.sdk.HookContext<Object> ctx,
                FlagEvaluationDetails<Object> details,
                Map<String, Object> hints) {
            stages.add("finally " + (ctx == context));
        }
    }

    @Test
    void legacyHookRunsForNewClient() {
        LegacyHook hook = new LegacyHook();
        legacyApi.addHooks(hook);
        api.setProviderAndWait(provider);

        api.getClient("domain")
                .getObjectValue(
                        "object",
                        new dev.openfeature.api.Value("default"),
                        null,
                        dev.openfeature.api.FlagEvaluationOptions.builder()
                                .hookHints(Map.of("hint", "given"))
                                .build());

        assertThat(hook.stages).containsExactly("before given", "after kept", "finally true");
        assertThat(((Value) hook.value).isStructure()).isTrue();
        assertThat(hook.context.getFlagKey()).isEqualTo("object");
        assertThat(hook.context.getType()).isEqualTo(FlagValueType.OBJECT);
        assertThat(hook.context.getDefaultValue()).isEqualTo(new Value("default"));
        assertThat(hook.context.getClientMetadata().getDomain()).isEqualTo("domain");
        assertThat(hook.context.getProviderMetadata().getName()).isEqualTo("InMemoryProvider");
        assertThat(hook.context.getCtx().getTargetingKey()).isEqualTo("from-hook");
        assertThat(legacyApi.getHooks()).containsExactly(hook);
        assertThat(api.getHooks()).hasSize(1);
    }

    @Test
    void legacyHookAcceptsNullAsDefault() {
        LegacyHook hook = new LegacyHook();
        legacyApi.addHooks(hook);
        api.setProviderAndWait(provider);

        assertThat(api.getClient().getStringValue("string", null)).isEqualTo("value");
        assertThat(hook.stages).containsExactly("before null", "after kept", "finally true");
    }

    @Test
    void legacyHookGetsTheErrorTheLegacyProviderThrew() {
        LegacyHook hook = new LegacyHook();
        legacyApi.addHooks(hook);
        legacyApi.setProviderAndWait(new RecordingProvider());

        api.getClient().getBooleanValue("throws", false);

        assertThat(hook.stages).containsExactly("before null", "error", "finally true");
        assertThat(hook.error).isSameAs(RecordingProvider.NOT_FOUND);
    }

    /** Records its stages, as a 2.0 hook. */
    private static class NewHook implements Hook<Object> {
        final List<String> stages = new ArrayList<>();
        ErrorDetails<Object> error;

        @Override
        public Optional<dev.openfeature.api.EvaluationContext> before(
                HookContext<Object> ctx, Map<String, Object> hints) {
            ctx.hookData().set("key", "kept");
            stages.add("before " + ctx.ctx().getTargetingKey());
            return Optional.of(new dev.openfeature.api.ImmutableContext("from-hook"));
        }

        @Override
        public void after(
                HookContext<Object> ctx,
                dev.openfeature.api.FlagEvaluationDetails<Object> details,
                Map<String, Object> hints) {
            stages.add("after " + ctx.hookData().get("key") + " " + details.value());
        }

        @Override
        public void error(HookContext<Object> ctx, ErrorDetails<Object> error, Map<String, Object> hints) {
            stages.add("error");
            this.error = error;
        }

        @Override
        public void finallyAfter(
                HookContext<Object> ctx,
                dev.openfeature.api.FlagEvaluationDetails<Object> details,
                Map<String, Object> hints) {
            stages.add("finally");
        }
    }

    @Test
    void newHookRunsForLegacyClient() {
        NewHook hook = new NewHook();
        api.addHooks(hook);
        legacyApi.setProviderAndWait(new RecordingProvider());

        legacyClient.getStringValue("flag", "default", new ImmutableContext("user"));
        assertThat(hook.stages).containsExactly("before user", "after kept value", "finally");

        hook.stages.clear();
        legacyClient.getStringValue("throws", "default", new ImmutableContext("user"));
        assertThat(hook.stages).containsExactly("before user", "error", "finally");
        assertThat(hook.error.errorCode()).isEqualTo(dev.openfeature.api.ErrorCode.FLAG_NOT_FOUND);
        assertThat(hook.error.exception()).containsInstanceOf(dev.openfeature.api.exceptions.FlagNotFoundError.class);
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void legacyCodeCanRunTheNewHookItself() {
        NewHook hook = new NewHook();
        api.addHooks(hook);
        dev.openfeature.sdk.Hook seen = legacyApi.getHooks().get(0);
        dev.openfeature.sdk.HookContext<Object> ctx = dev.openfeature.sdk.HookContext.builder()
                .flagKey("flag")
                .type(FlagValueType.STRING)
                .defaultValue("default")
                .ctx(new ImmutableContext("user"))
                .hookData(new dev.openfeature.sdk.DefaultHookData())
                .build();
        FlagEvaluationDetails<Object> details =
                FlagEvaluationDetails.builder().value("value").build();
        Map<String, Object> hints = Map.of();

        assertThat(seen.supportsFlagValueType(FlagValueType.STRING)).isTrue();
        Optional<EvaluationContext> result = seen.before(ctx, hints);
        seen.after(ctx, details, hints);
        seen.error(ctx, new FlagNotFoundError("missing"), hints);
        seen.finallyAfter(ctx, details, hints);

        assertThat(result.orElseThrow().getTargetingKey()).isEqualTo("from-hook");
        assertThat(hook.stages).containsExactly("before user", "after kept value", "error", "finally");
        assertThat(hook.error.errorCode()).isEqualTo(dev.openfeature.api.ErrorCode.FLAG_NOT_FOUND);
        assertThat(hook.error.exception()).containsInstanceOf(dev.openfeature.api.exceptions.FlagNotFoundError.class);
        assertThat(seen).isEqualTo(legacyApi.getHooks().get(0));
    }

    @Test
    void newErrorWithoutCodeIsAGeneralErrorForLegacyCode() {
        api.setProviderAndWait(new InMemoryProvider(Map.of()) {
            @Override
            public dev.openfeature.api.ProviderEvaluation<String> getStringEvaluation(
                    String key, String defaultValue, dev.openfeature.api.EvaluationContext ctx) {
                throw new dev.openfeature.api.exceptions.OpenFeatureError("broken") {
                    @Override
                    public dev.openfeature.api.ErrorCode getErrorCode() {
                        return null;
                    }
                };
            }
        });
        FeatureProvider seen = legacyApi.getProvider();

        assertThatThrownBy(() -> seen.getStringEvaluation("flag", "default", new ImmutableContext()))
                .isInstanceOf(dev.openfeature.sdk.exceptions.GeneralError.class)
                .hasMessage("broken");
    }

    /** A 1.x and a 2.0 hook in the same evaluations. */
    @Nested
    class ErrorStageSideBySide {
        private final LegacyHook legacyHook = new LegacyHook();
        private final NewHook newHook = new NewHook();

        @BeforeEach
        void addHooks() {
            legacyApi.addHooks(legacyHook);
            api.addHooks(newHook);
        }

        @Test
        void errorCodeReturnedByProvider() {
            for (dev.openfeature.api.ErrorCode code : dev.openfeature.api.ErrorCode.values()) {
                api.setProviderAndWait(resolving(() -> dev.openfeature.api.ProviderEvaluation.<String>builder()
                        .errorCode(code)
                        .errorMessage("message")
                        .build()));

                api.getClient().getStringValue("flag", "default");

                assertThat(newHook.error.errorCode()).isEqualTo(code);
                assertThat(newHook.error.exception()).isEmpty();
                // 1.23.0 makes a GeneralError of PROVIDER_FATAL here
                Class<?> expected = code == dev.openfeature.api.ErrorCode.PROVIDER_FATAL
                        ? FatalError.class
                        : ExceptionUtils.instantiateErrorByErrorCode(ErrorCode.valueOf(code.name()), "")
                                .getClass();
                assertThat(legacyHook.error)
                        .isExactlyInstanceOf(expected)
                        .hasMessage("message")
                        .hasNoCause();
            }
        }

        @Test
        void missingProvider() {
            api.getClient().getStringValue("flag", "default");

            assertThat(newHook.error.errorCode()).isEqualTo(dev.openfeature.api.ErrorCode.PROVIDER_NOT_READY);
            assertThat(newHook.error.exception()).isEmpty();
            assertThat(legacyHook.error)
                    .isExactlyInstanceOf(ProviderNotReadyError.class)
                    .hasMessage("Provider not yet initialized");
        }

        @Test
        void providerThatFailedForGood() {
            RecordingProvider failing = new RecordingProvider();
            failing.failure = new FatalError("wrong key");
            assertThatThrownBy(() -> legacyApi.setProviderAndWait(failing)).isSameAs(failing.failure);

            api.getClient().getStringValue("flag", "default");

            assertThat(newHook.error.errorCode()).isEqualTo(dev.openfeature.api.ErrorCode.PROVIDER_FATAL);
            assertThat(newHook.error.exception()).isEmpty();
            assertThat(legacyHook.error)
                    .isExactlyInstanceOf(FatalError.class)
                    .hasMessage("Provider is in an irrecoverable error state");
        }

        @Test
        void exceptionThrownByProvider() {
            RuntimeException thrown = new IllegalStateException("broken");
            api.setProviderAndWait(resolving(() -> {
                throw thrown;
            }));

            api.getClient().getStringValue("flag", "default");

            assertThat(newHook.error.exception()).containsSame(thrown);
            assertThat(legacyHook.error).isSameAs(thrown);
        }

        @Test
        void exceptionThrownByHook() {
            api.setProviderAndWait(provider);
            RuntimeException thrown = new IllegalStateException("broken");
            legacyApi.addHooks(new dev.openfeature.sdk.Hook<Object>() {
                @Override
                public void after(
                        dev.openfeature.sdk.HookContext<Object> ctx,
                        FlagEvaluationDetails<Object> details,
                        Map<String, Object> hints) {
                    throw thrown;
                }
            });

            api.getClient().getStringValue("string", "default");

            assertThat(newHook.error.exception()).containsSame(thrown);
            assertThat(newHook.error.details().value()).isEqualTo("default");
            assertThat(legacyHook.error).isSameAs(thrown);
        }

        private InMemoryProvider resolving(Supplier<dev.openfeature.api.ProviderEvaluation<String>> result) {
            return new InMemoryProvider(Map.of()) {
                @Override
                public dev.openfeature.api.ProviderEvaluation<String> getStringEvaluation(
                        String key, String defaultValue, dev.openfeature.api.EvaluationContext ctx) {
                    return result.get();
                }
            };
        }
    }
}
