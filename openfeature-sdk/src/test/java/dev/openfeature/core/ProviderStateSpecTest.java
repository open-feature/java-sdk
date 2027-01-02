package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.exceptions.FatalError;
import dev.openfeature.core.multiprovider.MultiProvider;
import dev.openfeature.core.providers.memory.InMemoryProvider;
import dev.openfeature.core.testutils.StubEventProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.simplify4u.slf4jmock.LoggerMock;
import org.slf4j.Logger;

/**
 * Providers own their state and report it with events, spec 2.8.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ProviderStateSpecTest {

    private static final ProviderEventDetails NO_DETAILS =
            ProviderEventDetails.builder().build();

    private final OpenFeatureAPI api = new DefaultOpenFeatureAPI();

    /** The events in the order the handlers got them, with the state the handler found. */
    private final List<String> handled = Collections.synchronizedList(new ArrayList<>());

    @FunctionalInterface
    private interface Initialization {
        void run(Provider provider) throws Exception;
    }

    private static class Provider extends StubEventProvider {
        private final Initialization initialization;

        Provider(Initialization initialization) {
            this.initialization = initialization;
        }

        @Override
        public Metadata getMetadata() {
            return () -> "spec-provider";
        }

        @Override
        public void initialize(EvaluationContext evaluationContext) throws Exception {
            initialization.run(this);
        }
    }

    private void recordEvents(ProviderEvent... events) {
        for (ProviderEvent event : events) {
            api.on(event, details -> handled.add(event + " in " + state()));
        }
    }

    private ProviderState state() {
        return api.getClient().getProviderState();
    }

    @AfterEach
    void shutDown() {
        api.shutdown();
        LoggerMock.clearMock(FeatureProviderStateManager.class);
    }

    @Specification(
            number = "2.8.2",
            text = "The provider MUST emit PROVIDER_READY before its initialize function terminates normally.")
    @Test
    @DisplayName("READY comes from the provider, and only once")
    void readyComesFromProvider() {
        recordEvents(ProviderEvent.PROVIDER_READY);

        api.setProviderAndWait(new Provider(provider -> provider.emitProviderReady(NO_DETAILS)));

        assertThat(state()).isEqualTo(ProviderState.READY);
        api.shutdown(); // waits for the handlers
        assertThat(handled).hasSize(1);
    }

    @Test
    @DisplayName("a provider that overrides nothing emits READY")
    void defaultInitializeEmitsReady() {
        api.setProviderAndWait(new StubEventProvider());
        assertThat(state()).isEqualTo(ProviderState.READY);
    }

    @Specification(
            number = "2.8.3",
            text = "The provider MUST emit PROVIDER_ERROR before its initialize function terminates abnormally.")
    @Test
    @DisplayName("ERROR and FATAL come from the provider, the caller gets the exception")
    void errorComesFromProvider() {
        RuntimeException failure = new FatalError("wrong key");
        recordEvents(ProviderEvent.PROVIDER_ERROR);

        assertThatThrownBy(() -> api.setProviderAndWait(new Provider(provider -> {
                    provider.emitProviderError(ProviderEventDetails.builder()
                            .errorCode(ErrorCode.PROVIDER_FATAL)
                            .build());
                    throw failure;
                })))
                .isSameAs(failure);

        assertThat(state()).isEqualTo(ProviderState.FATAL);
        await().until(() -> !handled.isEmpty());
        api.shutdown();
        assertThat(handled).containsExactly("PROVIDER_ERROR in FATAL");
    }

    @Test
    @DisplayName("without an event the SDK does not guess, but warns")
    void warnsWithoutOutcome() {
        Logger logger = mock(Logger.class);
        LoggerMock.setMock(FeatureProviderStateManager.class, logger);
        recordEvents(ProviderEvent.PROVIDER_READY, ProviderEvent.PROVIDER_ERROR);

        api.setProviderAndWait(new Provider(provider -> {}));
        assertThat(state()).isEqualTo(ProviderState.NOT_READY);

        IllegalStateException failure = new IllegalStateException("broken");
        assertThatThrownBy(() -> api.setProviderAndWait(new Provider(provider -> {
                    throw failure;
                })))
                .hasCause(failure);
        assertThat(state()).isEqualTo(ProviderState.NOT_READY);

        assertThat(handled).isEmpty();
        verify(logger)
                .warn(
                        anyString(),
                        eq("spec-provider"),
                        any(),
                        eq("PROVIDER_READY"),
                        eq(ProviderState.NOT_READY),
                        contains("emitProviderReady"));
        verify(logger)
                .warn(
                        anyString(),
                        eq("spec-provider"),
                        any(),
                        eq("PROVIDER_ERROR"),
                        eq(ProviderState.NOT_READY),
                        contains("emitProviderError"));
    }

    @Specification(
            number = "2.8.5.1",
            text =
                    "The SDK MUST treat such providers as READY from registration and MUST run PROVIDER_READY handlers on their behalf.")
    @Test
    @DisplayName("a provider without initialize is READY from its registration")
    void readyWithoutInitialize() {
        recordEvents(ProviderEvent.PROVIDER_READY);
        assertThat(state()).isEqualTo(ProviderState.NOT_READY);

        api.setProvider(new NoOpProvider());

        assertThat(state()).isEqualTo(ProviderState.READY);
        await().until(() -> !handled.isEmpty());
        assertThat(handled).containsExactly("PROVIDER_READY in READY");
    }

    @Specification(
            number = "5.3.5",
            text =
                    "When a provider emits an event, the SDK MUST update the provider status to the status associated with that event before invoking any event handlers for that event, so that handlers observe a consistent status.")
    @Test
    @DisplayName("handlers find the state of their event, and get events in the order emitted")
    void stateBeforeHandlers() {
        Provider provider = new Provider(self -> self.emitProviderReady(NO_DETAILS));
        api.setProviderAndWait(provider);
        recordEvents(ProviderEvent.PROVIDER_STALE);
        provider.emitProviderStale(NO_DETAILS);
        assertThat(state()).isEqualTo(ProviderState.STALE);
        await().until(() -> !handled.isEmpty());
        assertThat(handled).containsExactly("PROVIDER_STALE in STALE");

        List<String> messages = Collections.synchronizedList(new ArrayList<>());
        List<String> expected = new ArrayList<>();
        api.onProviderConfigurationChanged(details -> messages.add(details.message()));
        for (int i = 0; i < 500; i++) {
            expected.add("change " + i);
            provider.emitProviderConfigurationChanged(
                    ProviderEventDetails.builder().message("change " + i).build());
        }
        await().until(() -> messages.size() == expected.size());
        assertThat(messages).isEqualTo(expected);
        assertThat(state()).isEqualTo(ProviderState.STALE);
    }

    @Test
    @DisplayName("ERROR followed by a normal return stays ERROR, without READY handlers")
    void errorThenNormalReturn() {
        recordEvents(ProviderEvent.PROVIDER_READY, ProviderEvent.PROVIDER_ERROR);

        api.setProviderAndWait(new Provider(provider -> provider.emitProviderError(
                ProviderEventDetails.builder().errorCode(ErrorCode.GENERAL).build())));

        assertThat(state()).isEqualTo(ProviderState.ERROR);
        api.shutdown();
        assertThat(handled).containsExactly("PROVIDER_ERROR in ERROR");
    }

    @Test
    @DisplayName("an event from another thread is not overwritten when initialize ends 50 ms later")
    void noRaceWithEndOfInitialize() throws Exception {
        for (boolean wait : new boolean[] {true, false}) {
            for (int i = 0; i < 10; i++) {
                CountDownLatch ended = new CountDownLatch(1);
                Provider provider = new Provider(self -> {
                    self.emitProviderReady(NO_DETAILS);
                    Thread connection = new Thread(() -> self.emitProviderError(NO_DETAILS));
                    connection.start();
                    Thread.sleep(50);
                    connection.join();
                    ended.countDown();
                });
                if (wait) {
                    api.setProviderAndWait(provider);
                } else {
                    api.setProvider(provider);
                }
                ended.await();
                Thread.sleep(wait ? 0 : 20);
                assertThat(state()).isEqualTo(ProviderState.ERROR);
            }
        }
    }

    @Specification(
            number = "1.7.6",
            text =
                    "The client's provider status accessor MUST indicate NOT_READY once the shutdown function of the associated provider terminates.")
    @Test
    @DisplayName("NOT_READY after shutdown needs no event, later events are dropped")
    void notReadyAfterShutdown() {
        Provider provider = new Provider(self -> self.emitProviderReady(NO_DETAILS));
        FeatureProviderStateManager stateManager = new FeatureProviderStateManager(provider);
        stateManager.onEmit(ProviderEvent.PROVIDER_READY, NO_DETAILS);

        stateManager.close();
        assertThat(stateManager.getState()).isEqualTo(ProviderState.NOT_READY);

        stateManager.onEmit(ProviderEvent.PROVIDER_READY, NO_DETAILS);
        assertThat(stateManager.getState()).isEqualTo(ProviderState.NOT_READY);
    }

    @Test
    @DisplayName("a handler gets READY once, however late it is added")
    void handlerGetsReadyOnce() throws Exception {
        for (int i = 0; i < 50; i++) {
            OpenFeatureAPI fresh = new DefaultOpenFeatureAPI();
            List<String> calls = Collections.synchronizedList(new ArrayList<>());
            fresh.setProvider(new StubEventProvider());
            fresh.getClient().onProviderReady(details -> calls.add("ready"));
            await().until(() -> !calls.isEmpty());
            fresh.shutdown();
            assertThat(calls).hasSize(1);
        }
    }

    @Test
    @DisplayName("the providers of the SDK report their state")
    void firstPartyProviders() {
        api.setProviderAndWait(new InMemoryProvider(Map.of()));
        assertThat(state()).isEqualTo(ProviderState.READY);

        api.setProviderAndWait(new MultiProvider(List.of()));
        assertThat(state()).isEqualTo(ProviderState.READY);

        // one child without and one with an initialization
        api.setProviderAndWait(new MultiProvider(List.of(new NoOpProvider(), new InMemoryProvider(Map.of()))));
        assertThat(state()).isEqualTo(ProviderState.READY);

        assertMultiProviderFails(new IllegalStateException("broken"), ProviderState.ERROR);
        assertMultiProviderFails(new FatalError("wrong key"), ProviderState.FATAL);
    }

    private void assertMultiProviderFails(RuntimeException failure, ProviderState state) {
        Provider child = new Provider(provider -> {
            throw failure;
        });
        assertThatThrownBy(() -> api.setProviderAndWait(new MultiProvider(List.of(child))))
                .hasCauseInstanceOf(ExecutionException.class)
                .hasRootCause(failure);
        assertThat(state()).isEqualTo(state);
    }
}
