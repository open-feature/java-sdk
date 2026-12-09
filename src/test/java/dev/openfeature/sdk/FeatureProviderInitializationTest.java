package dev.openfeature.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@Timeout(10)
class FeatureProviderInitializationTest {
    private FeatureProviderStateManager manager;

    @AfterEach
    void shutdown() {
        manager.shutdown();
    }

    @ParameterizedTest
    @EnumSource(
            value = ProviderState.class,
            names = {"READY", "STALE", "ERROR", "FATAL"})
    void preservesStatusEstablishedDuringInitialization(ProviderState eventState) throws Exception {
        manager = managerDuringInitialization(() -> emitStatus(eventState));
        AtomicInteger automaticReady = new AtomicInteger();

        manager.initialize(null);
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

        assertEquals(eventState, manager.getState());
        assertEquals(0, automaticReady.get());
    }

    @ParameterizedTest
    @EnumSource(
            value = ProviderState.class,
            names = {"READY", "STALE", "ERROR", "FATAL"})
    void eventAfterInitializationSupersedesPendingNotification(ProviderState eventState) throws Exception {
        manager = managerDuringInitialization(() -> {});
        AtomicInteger automaticReady = new AtomicInteger();
        manager.initialize(null);

        emitStatus(eventState);
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

        assertEquals(eventState, manager.getState());
        assertEquals(0, automaticReady.get());
    }

    @Test
    void successfulInitializationWithoutEventsEmitsAutomaticReadyOnce() throws Exception {
        manager = managerDuringInitialization(() -> {});
        AtomicInteger automaticReady = new AtomicInteger();

        manager.initialize(null);
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

        assertEquals(ProviderState.READY, manager.getState());
        assertEquals(1, automaticReady.get());
    }

    @Test
    void ordinaryProviderReadyEventDoesNotHideSubsequentInitializationFailure() {
        manager = managerDuringInitialization(() -> {
            manager.onEmit(ProviderEvent.PROVIDER_READY, null);
            throw new FatalError("initialization failed after ready");
        });
        assertThrows(FatalError.class, () -> manager.initialize(null));
        assertEquals(ProviderState.FATAL, manager.getState());
    }

    @Test
    void configurationChangeDoesNotSuppressAutomaticReady() throws Exception {
        manager = managerDuringInitialization(() -> manager.onEmit(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, null));
        AtomicInteger automaticReady = new AtomicInteger();

        manager.initialize(null);
        manager.onEmit(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, null);
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

        assertEquals(ProviderState.READY, manager.getState());
        assertEquals(1, automaticReady.get());
    }

    @Test
    void shutdownCancelsPendingAutomaticReady() throws Exception {
        manager = managerDuringInitialization(() -> {});
        AtomicInteger automaticReady = new AtomicInteger();
        manager.initialize(null);

        manager.shutdown();
        manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

        assertEquals(ProviderState.NOT_READY, manager.getState());
        assertEquals(0, automaticReady.get());
    }

    @Test
    void initializationFinishingAfterShutdownDoesNotRestoreReady() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        manager = new FeatureProviderStateManager(new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) throws Exception {
                started.countDown();
                assertTrue(finish.await(1, TimeUnit.SECONDS));
            }
        });
        AtomicInteger automaticReady = new AtomicInteger();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> initialization = executor.submit(() -> {
                try {
                    manager.initialize(null);
                } catch (Exception error) {
                    throw new IllegalStateException(error);
                }
            });
            assertTrue(started.await(1, TimeUnit.SECONDS));
            manager.shutdown();
            finish.countDown();
            initialization.get(1, TimeUnit.SECONDS);
            manager.runInitializationHandler(provider -> automaticReady.incrementAndGet());

            assertEquals(ProviderState.NOT_READY, manager.getState());
            assertEquals(0, automaticReady.get());
        } finally {
            finish.countDown();
            executor.shutdownNow();
        }
    }

    private FeatureProviderStateManager managerDuringInitialization(Runnable action) {
        return new FeatureProviderStateManager(new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) {
                action.run();
            }
        });
    }

    private void emitStatus(ProviderState state) {
        ProviderEvent event = state == ProviderState.READY
                ? ProviderEvent.PROVIDER_READY
                : state == ProviderState.STALE ? ProviderEvent.PROVIDER_STALE : ProviderEvent.PROVIDER_ERROR;
        manager.onEmit(
                event,
                ProviderEventDetails.builder()
                        .errorCode(state == ProviderState.FATAL ? ErrorCode.PROVIDER_FATAL : ErrorCode.GENERAL)
                        .build());
    }
}
