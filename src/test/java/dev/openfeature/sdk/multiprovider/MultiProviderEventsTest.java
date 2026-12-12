package dev.openfeature.sdk.multiprovider;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import dev.openfeature.sdk.Awaitable;
import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.EventDetails;
import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderEvaluation;
import dev.openfeature.sdk.ProviderEvent;
import dev.openfeature.sdk.ProviderEventDetails;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import dev.openfeature.sdk.exceptions.ProviderNotReadyError;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(10)
class MultiProviderEventsTest {
    private static final ProviderEventDetails EMPTY =
            ProviderEventDetails.builder().build();
    private final OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
    private RecordingMultiProvider multiProvider;

    @AfterEach
    void shutdown() {
        api.shutdown();
        if (multiProvider != null) {
            multiProvider.shutdown();
        }
    }

    @Test
    void recoversAfterFailedInitializationAndNotifiesClient() throws Exception {
        RecoveringProvider child = spy(new RecoveringProvider(new ProviderNotReadyError("configuration timed out")));
        InMemoryProvider healthy = spy(new InMemoryProvider(Map.of()));
        multiProvider = new RecordingMultiProvider(List.of(healthy, child), new FirstSuccessfulStrategy());

        assertThrows(OpenFeatureError.class, () -> api.setProviderAndWait(multiProvider));
        assertEquals(ProviderState.ERROR, api.getClient().getProviderState());
        verify(child, never()).shutdown();
        verify(healthy, never()).shutdown();
        assertNotNull(multiProvider.getMetadata());

        BlockingQueue<EventDetails> ready = new LinkedBlockingQueue<>();
        api.onProviderReady(ready::add);
        child.emitProviderReady(EMPTY).await();

        assertNotNull(ready.poll(1, TimeUnit.SECONDS));
        assertEquals(ProviderState.READY, api.getClient().getProviderState());
        assertTrue(api.getClient().getBooleanValue("flag", false));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void propagatesJvmInitializationErrors(boolean precedingRecoverableFailure) {
        InMemoryProvider broken = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) {
                throw new NoClassDefFoundError("missing-provider-dependency");
            }
        };
        List<FeatureProvider> children = precedingRecoverableFailure
                ? List.of(new RecoveringProvider(new ProviderNotReadyError()), broken)
                : List.of(broken);
        multiProvider = new RecordingMultiProvider(children);

        OpenFeatureError failure = assertThrows(OpenFeatureError.class, () -> api.setProviderAndWait(multiProvider));
        ExecutionException initializationFailure = assertInstanceOf(ExecutionException.class, failure.getCause());
        assertInstanceOf(NoClassDefFoundError.class, initializationFailure.getCause());
        assertEquals(ProviderState.ERROR, api.getClient().getProviderState());
    }

    @Test
    void waitsForEveryFailedChildToRecover() {
        RecoveringProvider first = new RecoveringProvider(new ProviderNotReadyError());
        RecoveringProvider second = new RecoveringProvider(new ProviderNotReadyError());
        multiProvider = new RecordingMultiProvider(List.of(first, second));
        assertThrows(OpenFeatureError.class, () -> api.setProviderAndWait(multiProvider));
        multiProvider.events.clear();

        first.emitProviderReady(EMPTY).await();
        assertTrue(multiProvider.events.isEmpty());
        assertEquals(ProviderState.ERROR, api.getClient().getProviderState());

        second.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.READY, api.getClient().getProviderState()));
    }

    @Test
    void aggregatesRuntimeStatesAndSuppressesUnchangedStatusEvents() {
        InMemoryProvider first = new InMemoryProvider(Map.of());
        InMemoryProvider second = new InMemoryProvider(Map.of());
        multiProvider = new RecordingMultiProvider(List.of(first, second));
        api.setProviderAndWait(multiProvider);
        multiProvider.events.clear();

        first.emitProviderStale(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.STALE, api.getClient().getProviderState()));
        multiProvider.events.clear();
        second.emitProviderStale(EMPTY).await();
        assertTrue(multiProvider.events.isEmpty());

        ProviderEventDetails error = ProviderEventDetails.builder()
                .errorCode(ErrorCode.GENERAL)
                .message("offline")
                .build();
        second.emitProviderError(error).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.ERROR, api.getClient().getProviderState()));
        assertEquals(error, multiProvider.events.element().details);

        ProviderEventDetails recovered =
                ProviderEventDetails.builder().message("connected").build();
        second.emitProviderReady(recovered).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.STALE, api.getClient().getProviderState()));
        assertEquals(
                ProviderEvent.PROVIDER_STALE,
                multiProvider.events.stream().reduce((a, b) -> b).orElseThrow().event);
        first.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.READY, api.getClient().getProviderState()));
    }

    @Test
    void fatalStatusDominatesAndRecoveryRevealsOtherChildError() {
        InMemoryProvider first = new InMemoryProvider(Map.of());
        InMemoryProvider second = new InMemoryProvider(Map.of());
        multiProvider = new RecordingMultiProvider(List.of(first, second));
        api.setProviderAndWait(multiProvider);

        second.emitProviderError(ProviderEventDetails.builder()
                        .errorCode(ErrorCode.GENERAL)
                        .build())
                .await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.ERROR, api.getClient().getProviderState()));
        first.emitProviderError(ProviderEventDetails.builder()
                        .errorCode(ErrorCode.PROVIDER_FATAL)
                        .build())
                .await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.FATAL, api.getClient().getProviderState()));
        first.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.ERROR, api.getClient().getProviderState()));
        second.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.READY, api.getClient().getProviderState()));
    }

    @Test
    void fatalInitializationFailureIsNotHiddenByAnotherChildError() {
        RecoveringProvider first = new RecoveringProvider(new ProviderNotReadyError());
        RecoveringProvider second = new RecoveringProvider(new FatalError());
        multiProvider = new RecordingMultiProvider(List.of(first, second));
        assertThrows(FatalError.class, () -> api.setProviderAndWait(multiProvider));
        assertEquals(ProviderState.FATAL, api.getClient().getProviderState());

        second.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.ERROR, api.getClient().getProviderState()));
        first.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.READY, api.getClient().getProviderState()));
    }

    @Test
    void forwardsEveryConfigurationChangeWithoutChangingStatus() {
        InMemoryProvider child = new InMemoryProvider(Map.of());
        multiProvider = new RecordingMultiProvider(List.of(child));
        api.setProviderAndWait(multiProvider);
        child.emitProviderStale(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.STALE, api.getClient().getProviderState()));
        multiProvider.events.clear();

        ProviderEventDetails details = ProviderEventDetails.builder()
                .flagsChanged(List.of("flag"))
                .message("updated")
                .build();
        BlockingQueue<EventDetails> changed = new LinkedBlockingQueue<>();
        api.onProviderConfigurationChanged(changed::add);
        child.emitProviderConfigurationChanged(details).await();
        child.emitProviderConfigurationChanged(details).await();
        await().untilAsserted(() -> assertEquals(2, changed.size()));
        assertEquals(List.of("flag"), changed.element().getFlagsChanged());
        assertEquals("updated", changed.element().getMessage());
        assertEquals(ProviderState.STALE, api.getClient().getProviderState());
    }

    @Test
    void successfulInitializationDoesNotOverwriteAnEventEmittedDuringInitialization() {
        InMemoryProvider child = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) throws Exception {
                super.initialize(context);
                emitProviderStale(EMPTY).await();
            }
        };
        multiProvider = new RecordingMultiProvider(List.of(child));
        api.setProviderAndWait(multiProvider);
        await().untilAsserted(
                        () -> assertEquals(ProviderState.STALE, api.getClient().getProviderState()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void startupStaleNotifiesReadyOnlyAfterRecovery(boolean waitForInit) throws Exception {
        InMemoryProvider child = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) throws Exception {
                super.initialize(context);
                emitProviderStale(EMPTY).await();
            }
        };
        multiProvider = new RecordingMultiProvider(List.of(child));
        AtomicInteger readyEvents = new AtomicInteger();
        AtomicInteger staleEvents = new AtomicInteger();
        CountDownLatch staleDelivered = new CountDownLatch(1);
        multiProvider.addEventObserver((event, details) -> {
            if (event == ProviderEvent.PROVIDER_STALE) {
                staleDelivered.countDown();
            }
        });
        api.onProviderReady(details -> readyEvents.incrementAndGet());
        api.onProviderStale(details -> staleEvents.incrementAndGet());
        if (waitForInit) {
            api.setProviderAndWait(multiProvider);
            assertEquals(ProviderState.STALE, api.getClient().getProviderState());
        } else {
            api.setProvider(multiProvider);
        }
        assertTrue(staleDelivered.await(1, TimeUnit.SECONDS));
        assertEquals(ProviderState.STALE, api.getClient().getProviderState());
        child.emitProviderReady(EMPTY).await();
        multiProvider.emitProviderConfigurationChanged(EMPTY).await();
        assertEquals(ProviderState.READY, api.getClient().getProviderState());
        // Drain handlers so a delayed automatic READY cannot escape the count assertion.
        api.shutdown();
        assertEquals(1, readyEvents.get());
        assertEquals(1, staleEvents.get());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unrecoveredFatalInitializationNotifiesErrorOnce(boolean waitForInit) throws Exception {
        multiProvider = new RecordingMultiProvider(List.of(new RecoveringProvider(new FatalError())));
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch delivered = new CountDownLatch(1);
        api.onProviderError(details -> errors.incrementAndGet());
        multiProvider.addEventObserver((event, details) -> {
            if (event == ProviderEvent.PROVIDER_ERROR) {
                delivered.countDown();
            }
        });
        if (waitForInit) {
            assertThrows(FatalError.class, () -> api.setProviderAndWait(multiProvider));
            assertEquals(ProviderState.FATAL, api.getClient().getProviderState());
        } else {
            api.setProvider(multiProvider);
        }
        assertTrue(delivered.await(1, TimeUnit.SECONDS));
        assertEquals(ProviderState.FATAL, api.getClient().getProviderState());
        api.shutdown();
        assertEquals(1, errors.get());
    }

    @Test
    void asyncInitializationPreservesStaleAndOnlyNotifiesReadyAfterRecovery() throws Exception {
        CountDownLatch previousShutdown = new CountDownLatch(1);
        InMemoryProvider previous = new InMemoryProvider(Map.of()) {
            @Override
            public void shutdown() {
                super.shutdown();
                previousShutdown.countDown();
            }
        };
        api.setProviderAndWait(previous);
        InMemoryProvider child = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) throws Exception {
                super.initialize(context);
                emitProviderStale(EMPTY).await();
            }
        };
        multiProvider = new RecordingMultiProvider(List.of(child)) {
            @Override
            public Awaitable emit(ProviderEvent event, ProviderEventDetails details) {
                Awaitable emitted = super.emit(event, details);
                if (event == ProviderEvent.PROVIDER_STALE) {
                    // Force delivery before the outer SDK commits successful initialization.
                    emitted.await();
                }
                return emitted;
            }
        };
        AtomicInteger readyEvents = new AtomicInteger();
        api.onProviderReady(details -> {
            if (multiProvider.getMetadata().getName().equals(details.getProviderName())) {
                readyEvents.incrementAndGet();
            }
        });

        api.setProvider(multiProvider);
        // The previous provider is shut down after initialization and its automatic notification.
        assertTrue(previousShutdown.await(1, TimeUnit.SECONDS));
        assertEquals(ProviderState.STALE, api.getClient().getProviderState());

        child.emitProviderReady(EMPTY).await();
        await().untilAsserted(
                        () -> assertEquals(ProviderState.READY, api.getClient().getProviderState()));
        // Drain event handlers before checking that only the recovery produced a ready notification.
        api.shutdown();
        assertEquals(1, readyEvents.get());
    }

    @Test
    void notReadyChildTakesPrecedenceOverErrorWhileInitializationIsPending() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        InMemoryProvider pending = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) throws Exception {
                started.countDown();
                assertTrue(finish.await(1, TimeUnit.SECONDS));
                super.initialize(context);
            }
        };
        InMemoryProvider other = new InMemoryProvider(Map.of());
        multiProvider = new RecordingMultiProvider(List.of(pending, other));
        api.setProvider(multiProvider);
        try {
            assertTrue(started.await(1, TimeUnit.SECONDS));
            other.emitProviderError(ProviderEventDetails.builder()
                            .errorCode(ErrorCode.GENERAL)
                            .build())
                    .await();
            assertEquals(ProviderState.NOT_READY, api.getClient().getProviderState());
            assertTrue(multiProvider.events.isEmpty());
        } finally {
            finish.countDown();
        }
        await().untilAsserted(
                        () -> assertEquals(ProviderState.ERROR, api.getClient().getProviderState()));
    }

    @Test
    void retainsRecoveryWhileOtherChildrenAreStillInitializing() throws Exception {
        RecoveringProvider child = new RecoveringProvider(new ProviderNotReadyError());
        InMemoryProvider other = new InMemoryProvider(Map.of());
        MultiProviderStatusTracker tracker =
                new MultiProviderStatusTracker((event, details) -> {}, (event, details) -> {});
        try {
            tracker.attach(List.of(child, other));
            assertThrows(ProviderNotReadyError.class, () -> tracker.initialize(child, null, null));
            child.emitProviderReady(EMPTY).await();
            tracker.initialize(other, null, null);
            assertEquals(ProviderState.READY, tracker.initialized());
        } finally {
            tracker.detach();
            child.shutdown();
            other.shutdown();
        }
    }

    @Test
    void removesChildObserversOnShutdown() throws Exception {
        InMemoryProvider child = new InMemoryProvider(Map.of());
        multiProvider = new RecordingMultiProvider(List.of(child));
        multiProvider.initialize(null);
        multiProvider.shutdown();
        multiProvider.events.clear();
        assertEquals(Awaitable.FINISHED, child.emitProviderReady(EMPTY));
        assertTrue(multiProvider.events.isEmpty());
    }

    private static class RecordingMultiProvider extends MultiProvider {
        final BlockingQueue<RecordedEvent> events = new LinkedBlockingQueue<>();

        RecordingMultiProvider(List<FeatureProvider> providers) {
            super(providers);
        }

        RecordingMultiProvider(List<FeatureProvider> providers, Strategy strategy) {
            super(providers, strategy);
        }

        @Override
        public Awaitable emit(ProviderEvent event, ProviderEventDetails details) {
            events.add(new RecordedEvent(event, details));
            return super.emit(event, details);
        }
    }

    private static class RecordedEvent {
        final ProviderEvent event;
        final ProviderEventDetails details;

        RecordedEvent(ProviderEvent event, ProviderEventDetails details) {
            this.event = event;
            this.details = details;
        }
    }

    private static class RecoveringProvider extends InMemoryProvider {
        private final RuntimeException failure;

        RecoveringProvider(RuntimeException failure) {
            super(Map.of());
            this.failure = failure;
        }

        @Override
        public void initialize(EvaluationContext context) {
            throw failure;
        }

        @Override
        public ProviderEvaluation<Boolean> getBooleanEvaluation(
                String key, Boolean defaultValue, EvaluationContext context) {
            return ProviderEvaluation.<Boolean>builder().value(true).build();
        }
    }
}
