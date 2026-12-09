package dev.openfeature.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vmlens.api.AllInterleavings;
import com.vmlens.api.Runner;
import dev.openfeature.sdk.exceptions.FatalError;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FeatureProviderInitializationCT {
    @Test
    void explicitInitializationFailureCannotOverwriteRecovery() throws Exception {
        try (AllInterleavings interleavings = new AllInterleavings("Explicit initialization failure versus recovery")) {
            while (interleavings.hasNext()) {
                FeatureProvider provider = mock(FeatureProvider.class);
                when(provider.getMetadata()).thenReturn(() -> "recovering-provider");
                FeatureProviderStateManager manager = new FeatureProviderStateManager(provider);
                AtomicBoolean outcomeEstablished = new AtomicBoolean();
                AtomicBoolean recovered = new AtomicBoolean();
                doAnswer(invocation -> {
                            manager.onInitializationEvent(
                                    ProviderEvent.PROVIDER_ERROR,
                                    ProviderEventDetails.builder()
                                            .errorCode(ErrorCode.PROVIDER_FATAL)
                                            .build());
                            outcomeEstablished.set(true);
                            throw new FatalError();
                        })
                        .when(provider)
                        .initialize(any(EvaluationContext.class), nullable(String.class));

                Runner.runParallel(
                        () -> assertThrows(FatalError.class, () -> manager.initialize(ImmutableContext.EMPTY)), () -> {
                            if (outcomeEstablished.get()) {
                                manager.onEmit(ProviderEvent.PROVIDER_READY, null);
                                recovered.set(true);
                            }
                        });

                assertThat(manager.getState()).isEqualTo(recovered.get() ? ProviderState.READY : ProviderState.FATAL);
            }
        }
    }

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
