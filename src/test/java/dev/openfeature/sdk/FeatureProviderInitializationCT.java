package dev.openfeature.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vmlens.api.AllInterleavings;
import com.vmlens.api.Runner;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FeatureProviderInitializationCT {
    @Test
    void readyNotificationDoesNotOvertakeProcessedStaleEvent() throws Exception {
        try (AllInterleavings interleavings = new AllInterleavings("Initialization ready versus stale event")) {
            while (interleavings.hasNext()) {
                FeatureProvider provider = mock(FeatureProvider.class);
                when(provider.getMetadata()).thenReturn(() -> "initializing-provider");
                FeatureProviderStateManager manager = new FeatureProviderStateManager(provider);
                AtomicInteger readyNotifications = new AtomicInteger();
                manager.initialize(null);

                Runner.runParallel(
                        () -> manager.runInitializationHandler(initialized -> {
                            assertThat(manager.getState()).isEqualTo(ProviderState.READY);
                            readyNotifications.incrementAndGet();
                        }),
                        () -> manager.onEmit(ProviderEvent.PROVIDER_STALE, null));

                assertThat(manager.getState()).isEqualTo(ProviderState.STALE);
                assertThat(readyNotifications.get()).isBetween(0, 1);
            }
        }
    }
}
