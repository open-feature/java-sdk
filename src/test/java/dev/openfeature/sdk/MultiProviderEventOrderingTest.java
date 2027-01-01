package dev.openfeature.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.openfeature.sdk.multiprovider.MultiProvider;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class MultiProviderEventOrderingTest {
    private static final int DELIVERY_TIMEOUT_SECONDS = 1;
    private static final ProviderEventDetails EMPTY =
            ProviderEventDetails.builder().build();

    @Test
    void aggregateRecoveryWaitsForEarlierFatalDeliveryWithoutBlockingChildEmissions() throws Exception {
        InMemoryProvider child = new InMemoryProvider(Map.of());
        MultiProvider multi = new MultiProvider(List.of(child));
        FeatureProviderStateManager manager = new FeatureProviderStateManager(multi);
        CountDownLatch fatalStarted = new CountDownLatch(1);
        CountDownLatch releaseFatal = new CountDownLatch(1);
        CountDownLatch readyDelivered = new CountDownLatch(1);
        manager.initialize(null);
        ((EventProvider) multi).setEventProviderListener((event, details) -> {
            if (event == ProviderEvent.PROVIDER_ERROR) {
                fatalStarted.countDown();
                // Pause before updating SDK state, allowing a concurrent READY delivery to overtake it.
                try {
                    releaseFatal.await();
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(error);
                }
            }
            manager.onEmit(event, details);
            if (event == ProviderEvent.PROVIDER_READY) {
                readyDelivered.countDown();
            }
        });
        try {
            child.emitProviderError(ProviderEventDetails.builder()
                            .errorCode(ErrorCode.PROVIDER_FATAL)
                            .build())
                    .await();
            assertTrue(fatalStarted.await(DELIVERY_TIMEOUT_SECONDS, TimeUnit.SECONDS));

            // Both child emissions complete even though composite delivery is still blocked.
            child.emitProviderReady(EMPTY).await();
            assertFalse(readyDelivered.await(DELIVERY_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            releaseFatal.countDown();
            assertTrue(readyDelivered.await(DELIVERY_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            assertEquals(ProviderState.READY, manager.getState());
        } finally {
            releaseFatal.countDown();
            multi.shutdown();
        }
    }
}
