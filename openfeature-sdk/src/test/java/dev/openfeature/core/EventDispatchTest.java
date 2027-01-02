package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.Value;
import dev.openfeature.core.internal.AutoCloseableReentrantReadWriteLock;
import dev.openfeature.core.testutils.TestStackedEmitCallsProvider;
import dev.openfeature.core.testutils.testProvider.TestProvider;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class EventDispatchTest {

    private final ProviderEventDetails details = ProviderEventDetails.builder().build();

    @Test
    @DisplayName("should not deadlock on emit called during emit")
    void doesNotDeadlockOnEmitStackedCalls() {
        new DefaultOpenFeatureAPI().setProviderAndWait(new TestStackedEmitCallsProvider());
    }

    @Test
    @DisplayName("should update the state at once and run handlers later, without blocking the provider that emits")
    void doesNotBlockTheProvider() throws Exception {
        var lock = new AutoCloseableReentrantReadWriteLock();
        var api = new DefaultOpenFeatureAPI(lock);
        var provider = TestProvider.builder().initsToReady();
        api.setProviderAndWait(provider);
        var handled = new CountDownLatch(1);
        api.onProviderStale(event -> handled.countDown());

        Awaitable emission;
        try (var ignored = lock.writeLockAutoCloseable()) {
            emission = provider.emitProviderStale(details);
            assertThat(handled.await(200, TimeUnit.MILLISECONDS)).isFalse();
            assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.STALE);
        }

        emission.await();
        assertThat(handled.await(1, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    @DisplayName("should let a provider emit after the API was shut down, and use it again")
    void providerSurvivesShutdown() {
        var provider = TestProvider.builder().initsToReady();
        var api = new DefaultOpenFeatureAPI();
        api.setProviderAndWait(provider);
        api.shutdown();

        assertThat(provider.emitProviderStale(details)).isSameAs(Awaitable.FINISHED);
        api.setProviderAndWait(provider);
        provider.emitProviderStale(details).await();

        assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.STALE);
    }

    @Test
    @DisplayName("should keep the state an event sets while a slow initialization is running")
    void keepsStateSetDuringInitialization() throws Exception {
        var mayFinish = new EmissionAwaitable();
        var ready = new CountDownLatch(1);
        var provider = TestProvider.builder().initWaitsFor(mayFinish).initsToReady();
        var api = new DefaultOpenFeatureAPI();
        api.onProviderReady(event -> ready.countDown());
        api.setProvider(provider);

        provider.emitProviderError(details).await();
        assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.ERROR);

        mayFinish.wakeup();
        assertThat(ready.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.ERROR);
    }

    @Test
    @DisplayName("should let a provider wait for its own event inside initialize")
    void providerCanWaitInsideInitialize() throws Exception {
        for (boolean onOtherThread : new boolean[] {false, true}) {
            for (boolean andWait : new boolean[] {false, true}) {
                var ready = new CountDownLatch(1);
                var provider = new EmittingProvider(onOtherThread);
                var api = new DefaultOpenFeatureAPI();
                api.onProviderReady(event -> ready.countDown());
                if (andWait) {
                    api.setProviderAndWait(provider);
                } else {
                    api.setProvider(provider);
                }
                assertThat(ready.await(1, TimeUnit.SECONDS)).isTrue();
                assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.STALE);
            }
        }
    }

    /** Waits for an event it emits in initialize, on the same thread or on another one. */
    private static class EmittingProvider extends EventProvider {
        private final NoOpProvider flags = new NoOpProvider();
        private final boolean onOtherThread;

        EmittingProvider(boolean onOtherThread) {
            this.onOtherThread = onOtherThread;
        }

        @Override
        public void initialize(EvaluationContext evaluationContext) throws Exception {
            Runnable emitAndWait = () ->
                    emitProviderStale(ProviderEventDetails.builder().build()).await();
            if (onOtherThread) {
                var thread = new Thread(emitAndWait);
                thread.start();
                thread.join();
            } else {
                emitAndWait.run();
            }
        }

        @Override
        public Metadata getMetadata() {
            return () -> "emitting";
        }

        @Override
        public ProviderEvaluation<Boolean> getBooleanEvaluation(
                String key, Boolean defaultValue, EvaluationContext ctx) {
            return flags.getBooleanEvaluation(key, defaultValue, ctx);
        }

        @Override
        public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
            return flags.getStringEvaluation(key, defaultValue, ctx);
        }

        @Override
        public ProviderEvaluation<Integer> getIntegerEvaluation(
                String key, Integer defaultValue, EvaluationContext ctx) {
            return flags.getIntegerEvaluation(key, defaultValue, ctx);
        }

        @Override
        public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
            return flags.getDoubleEvaluation(key, defaultValue, ctx);
        }

        @Override
        public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
            return flags.getObjectEvaluation(key, defaultValue, ctx);
        }
    }
}
