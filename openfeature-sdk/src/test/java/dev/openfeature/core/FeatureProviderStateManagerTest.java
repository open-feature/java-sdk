package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.Value;
import dev.openfeature.api.exceptions.FatalError;
import dev.openfeature.api.exceptions.GeneralError;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.annotation.Nullable;
import lombok.SneakyThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FeatureProviderStateManagerTest {

    private FeatureProviderStateManager wrapper;
    private TestDelegate testDelegate;

    @BeforeEach
    public void setUp() {
        testDelegate = new TestDelegate();
        wrapper = new FeatureProviderStateManager(testDelegate);
        testDelegate.attach((event, details) -> {
            wrapper.onEmit(event, details);
            return Awaitable.FINISHED;
        });
    }

    @SneakyThrows
    @Test
    void shouldPassDomainToDelegateOnInit() {
        wrapper.initialize(null, "billing");
        assertThat(testDelegate.initDomain.get()).isEqualTo("billing");
    }

    @SneakyThrows
    @Test
    void shouldOnlyCallInitOnce() {
        wrapper.initialize(null);
        wrapper.initialize(null);
        assertThat(testDelegate.initCalled.get()).isOne();
    }

    @SneakyThrows
    @Test
    void shouldCallInitTwiceWhenShutDownInTheMeantime() {
        wrapper.initialize(null);
        wrapper.shutdown();
        wrapper.initialize(null);
        assertThat(testDelegate.initCalled.get()).isEqualTo(2);
        assertThat(testDelegate.shutdownCalled.get()).isOne();
    }

    @Test
    void shouldSetStateToNotReadyAfterConstruction() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
    }

    @SneakyThrows
    @Test
    @Specification(
            number = "1.7.3",
            text =
                    "The client's provider status accessor MUST indicate READY if the initialize function of the associated provider terminates normally.")
    void shouldSetStateToReadyAfterInit() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.initialize(null);
        assertThat(wrapper.getState()).isEqualTo(ProviderState.READY);
    }

    @SneakyThrows
    @Test
    void shouldSetStateToNotReadyAfterShutdown() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.initialize(null);
        assertThat(wrapper.getState()).isEqualTo(ProviderState.READY);
        wrapper.shutdown();
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
    }

    @Specification(
            number = "1.7.4",
            text =
                    "The client's provider status accessor MUST indicate ERROR if the initialize function of the associated provider terminates abnormally.")
    @Test
    void shouldSetStateToErrorAfterErrorOnInit() {
        testDelegate.throwOnInit = new Exception();
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        assertThrows(Exception.class, () -> wrapper.initialize(null));
        assertThat(wrapper.getState()).isEqualTo(ProviderState.ERROR);
    }

    @Specification(
            number = "1.7.4",
            text =
                    "The client's provider status accessor MUST indicate ERROR if the initialize function of the associated provider terminates abnormally.")
    @Test
    void shouldSetStateToErrorAfterOpenFeatureErrorOnInit() {
        testDelegate.throwOnInit = new GeneralError();
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        assertThrows(GeneralError.class, () -> wrapper.initialize(null));
        assertThat(wrapper.getState()).isEqualTo(ProviderState.ERROR);
    }

    @Specification(
            number = "1.7.5",
            text =
                    "The client's provider status accessor MUST indicate FATAL if the initialize function of the associated provider terminates abnormally and indicates error code PROVIDER_FATAL.")
    @Test
    void shouldSetStateToErrorAfterFatalErrorOnInit() {
        testDelegate.throwOnInit = new FatalError();
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        assertThrows(FatalError.class, () -> wrapper.initialize(null));
        assertThat(wrapper.getState()).isEqualTo(ProviderState.FATAL);
    }

    @Specification(
            number = "5.3.5",
            text =
                    "If the provider emits an event, the value of the client's provider status MUST be updated accordingly.")
    @Test
    void shouldSetTheStateToReadyWhenAReadyEventIsEmitted() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.onEmit(ProviderEvent.PROVIDER_READY, null);
        assertThat(wrapper.getState()).isEqualTo(ProviderState.READY);
    }

    @Specification(
            number = "5.3.5",
            text =
                    "If the provider emits an event, the value of the client's provider status MUST be updated accordingly.")
    @Test
    void shouldSetTheStateToStaleWhenAStaleEventIsEmitted() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.onEmit(ProviderEvent.PROVIDER_STALE, null);
        assertThat(wrapper.getState()).isEqualTo(ProviderState.STALE);
    }

    @Specification(
            number = "5.3.5",
            text =
                    "If the provider emits an event, the value of the client's provider status MUST be updated accordingly.")
    @Test
    void shouldSetTheStateToErrorWhenAnErrorEventIsEmitted() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.onEmit(
                ProviderEvent.PROVIDER_ERROR,
                ProviderEventDetails.builder().errorCode(ErrorCode.GENERAL).build());
        assertThat(wrapper.getState()).isEqualTo(ProviderState.ERROR);
    }

    @Specification(
            number = "5.3.5",
            text =
                    "If the provider emits an event, the value of the client's provider status MUST be updated accordingly.")
    @Test
    void shouldSetTheStateToFatalWhenAFatalErrorEventIsEmitted() {
        assertThat(wrapper.getState()).isEqualTo(ProviderState.NOT_READY);
        wrapper.onEmit(
                ProviderEvent.PROVIDER_ERROR,
                ProviderEventDetails.builder()
                        .errorCode(ErrorCode.PROVIDER_FATAL)
                        .build());
        assertThat(wrapper.getState()).isEqualTo(ProviderState.FATAL);
    }

    @SneakyThrows
    @Test
    void shouldInitializeEvenIfAnEventCameFirst() {
        wrapper.onEmit(ProviderEvent.PROVIDER_STALE, null);
        wrapper.initialize(null);
        assertThat(testDelegate.initCalled.get()).isOne();
        assertThat(wrapper.getState()).isEqualTo(ProviderState.READY);
    }

    static class TestDelegate extends EventProvider {
        private final AtomicInteger initCalled = new AtomicInteger();
        private final AtomicInteger shutdownCalled = new AtomicInteger();
        private final AtomicReference<String> initDomain = new AtomicReference<>();
        private @Nullable Exception throwOnInit;

        @Override
        public Metadata getMetadata() {
            return null;
        }

        @Override
        public ProviderEvaluation<Boolean> getBooleanEvaluation(
                String key, Boolean defaultValue, EvaluationContext ctx) {
            return null;
        }

        @Override
        public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
            return null;
        }

        @Override
        public ProviderEvaluation<Integer> getIntegerEvaluation(
                String key, Integer defaultValue, EvaluationContext ctx) {
            return null;
        }

        @Override
        public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
            return null;
        }

        @Override
        public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
            return null;
        }

        @Override
        public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
            initDomain.set(domain);
            initialize(evaluationContext);
        }

        @Override
        public void initialize(EvaluationContext evaluationContext) throws Exception {
            initCalled.incrementAndGet();
            if (throwOnInit != null) {
                emitProviderError(ProviderEventDetails.builder()
                        .errorCode(throwOnInit instanceof FatalError ? ErrorCode.PROVIDER_FATAL : ErrorCode.GENERAL)
                        .build());
                throw throwOnInit;
            }
            emitProviderReady(ProviderEventDetails.builder().build());
        }

        @Override
        public void shutdown() {
            shutdownCalled.incrementAndGet();
        }
    }
}
