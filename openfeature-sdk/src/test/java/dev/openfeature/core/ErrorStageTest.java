package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.ErrorDetails;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.Reason;
import dev.openfeature.api.exceptions.FatalError;
import dev.openfeature.api.exceptions.FlagNotFoundError;
import dev.openfeature.api.exceptions.OpenFeatureError;
import dev.openfeature.core.multiprovider.MultiProvider;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What error hooks get, depending on where the error comes from.
 */
class ErrorStageTest {

    private final OpenFeatureAPI api = new DefaultOpenFeatureAPI();
    private final FeatureProvider provider = mock(FeatureProvider.class);
    private final RecordingHook hook = new RecordingHook();

    @BeforeEach
    void setUp() {
        when(provider.getMetadata()).thenReturn(() -> "mock");
        api.addHooks(hook);
    }

    @Test
    @DisplayName("an error code returned by the provider comes without an exception")
    void returnedErrorCode() {
        returns(ErrorCode.FLAG_NOT_FOUND, "no such flag");
        api.setProviderAndWait(provider);

        FlagEvaluationDetails<String> details = evaluate();

        assertError(details, ErrorCode.FLAG_NOT_FOUND, "no such flag");
        assertThat(hook.error.exception()).isEmpty();
    }

    @Test
    @DisplayName("a missing provider comes without an exception")
    void missingProvider() {
        FlagEvaluationDetails<String> details = evaluate();

        assertError(details, ErrorCode.PROVIDER_NOT_READY, "Provider not yet initialized");
        assertThat(hook.error.exception()).isEmpty();
    }

    @Test
    @DisplayName("a provider that failed for good comes without an exception")
    void fatalProvider() throws Exception {
        doThrow(new FatalError("wrong key")).when(provider).initialize(any(), any());
        api.setProvider("fatal", provider);
        await().until(() -> api.getClient("fatal").getProviderState() == ProviderState.FATAL);

        FlagEvaluationDetails<String> details = api.getClient("fatal").getStringDetails("flag", "default");

        assertError(details, ErrorCode.PROVIDER_FATAL, "Provider is in an irrecoverable error state");
        assertThat(hook.error.exception()).isEmpty();
    }

    @Test
    @DisplayName("an exception thrown by the provider is passed on as the same object")
    void thrownByProvider() {
        for (RuntimeException thrown :
                List.of(new FlagNotFoundError("no such flag"), new IllegalStateException("broken"))) {
            doThrow(thrown).when(provider).getStringEvaluation(any(), any(), any());
            api.setProviderAndWait(provider);

            FlagEvaluationDetails<String> details = evaluate();

            assertError(
                    details,
                    thrown instanceof FlagNotFoundError ? ErrorCode.FLAG_NOT_FOUND : ErrorCode.GENERAL,
                    thrown.getMessage());
            assertThat(hook.error.exception()).containsSame(thrown);
        }
    }

    @Test
    @DisplayName("an error without a code is a general error")
    void thrownWithoutCode() {
        OpenFeatureError thrown = new OpenFeatureError("broken") {
            @Override
            public ErrorCode getErrorCode() {
                return null;
            }
        };
        doThrow(thrown).when(provider).getStringEvaluation(any(), any(), any());
        api.setProviderAndWait(provider);

        assertError(evaluate(), ErrorCode.GENERAL, "broken");
        assertThat(hook.error.exception()).containsSame(thrown);
    }

    @Test
    @DisplayName("an exception thrown by a before or after hook is passed on as the same object")
    void thrownByHook() {
        returns(null, null);
        api.setProviderAndWait(provider);

        hook.thrownBefore = new IllegalStateException("before");
        assertError(evaluate(), ErrorCode.GENERAL, "before");
        assertThat(hook.error.exception()).containsSame(hook.thrownBefore);

        hook.thrownBefore = null;
        hook.thrownAfter = new IllegalStateException("after");
        assertError(evaluate(), ErrorCode.GENERAL, "after");
        assertThat(hook.error.exception()).containsSame(hook.thrownAfter);
    }

    @Test
    @DisplayName("hooks of a provider inside a multi-provider get the error of that provider")
    void multiProvider() {
        RecordingHook childHook = new RecordingHook();
        api.clearHooks();
        when(provider.getProviderHooks()).thenReturn(List.of(childHook));
        returns(ErrorCode.PARSE_ERROR, "unreadable");
        api.setProviderAndWait(new MultiProvider(List.of(provider)));

        evaluate();
        assertThat(childHook.error.errorCode()).isEqualTo(ErrorCode.PARSE_ERROR);
        assertThat(childHook.error.errorMessage()).isEqualTo("unreadable");
        assertThat(childHook.error.details()).isSameAs(childHook.last);
        assertThat(childHook.error.exception()).isEmpty();

        RuntimeException thrown = new IllegalStateException("broken");
        doThrow(thrown).when(provider).getStringEvaluation(any(), any(), any());
        evaluate();
        assertThat(childHook.error.errorCode()).isEqualTo(ErrorCode.GENERAL);
        assertThat(childHook.error.exception()).containsSame(thrown);
    }

    private FlagEvaluationDetails<String> evaluate() {
        return api.getClient().getStringDetails("flag", "default");
    }

    private void returns(ErrorCode errorCode, String errorMessage) {
        when(provider.getStringEvaluation(any(), any(), any()))
                .thenReturn(ProviderEvaluation.<String>builder()
                        .value("value")
                        .errorCode(errorCode)
                        .errorMessage(errorMessage)
                        .build());
    }

    private void assertError(FlagEvaluationDetails<String> details, ErrorCode errorCode, String errorMessage) {
        assertThat(hook.error.details()).isSameAs(details).isSameAs(hook.last);
        assertThat(details.value()).isEqualTo("default");
        assertThat(details.reason()).isEqualTo(Reason.ERROR.toString());
        assertThat(hook.error.errorCode()).isEqualTo(errorCode);
        assertThat(hook.error.errorMessage()).isEqualTo(errorMessage);
    }

    private static class RecordingHook implements Hook<Object> {
        RuntimeException thrownBefore;
        RuntimeException thrownAfter;
        ErrorDetails<Object> error;
        FlagEvaluationDetails<Object> last;

        @Override
        public Optional<EvaluationContext> before(HookContext<Object> ctx, Map<String, Object> hints) {
            if (thrownBefore != null) {
                throw thrownBefore;
            }
            return Optional.empty();
        }

        @Override
        public void after(HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
            if (thrownAfter != null) {
                throw thrownAfter;
            }
        }

        @Override
        public void error(HookContext<Object> ctx, ErrorDetails<Object> error, Map<String, Object> hints) {
            this.error = error;
        }

        @Override
        public void finallyAfter(
                HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
            last = details;
        }
    }
}
