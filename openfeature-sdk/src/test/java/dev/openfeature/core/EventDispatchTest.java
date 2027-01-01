package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.api.Awaitable;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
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
    @DisplayName("should process events under the read lock, without blocking the provider that emits")
    void processesEventsUnderReadLock() throws Exception {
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
            assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.READY);
        }

        emission.await();
        assertThat(api.getClient().getProviderState()).isEqualTo(ProviderState.STALE);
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
}
