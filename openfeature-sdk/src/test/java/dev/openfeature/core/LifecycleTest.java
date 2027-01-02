package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.openfeature.api.EventProvider;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.api.exceptions.GeneralError;
import dev.openfeature.core.testutils.StubEventProvider;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.InOrder;

/**
 * Initialize and shutdown of one provider run one after the other, unless the initialization hangs.
 */
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class LifecycleTest {

    private final OpenFeatureAPI api = new DefaultOpenFeatureAPI();
    private final EventProvider provider = spy(new StubEventProvider());
    private final CountDownLatch initializing = new CountDownLatch(1);
    private final CountDownLatch mayFinish = new CountDownLatch(1);

    private void initializeSlowly(Exception failure) throws Exception {
        doAnswer(invocation -> {
                    initializing.countDown();
                    mayFinish.await();
                    ProviderEventDetails details =
                            ProviderEventDetails.builder().build();
                    if (failure != null) {
                        provider.emitProviderError(details);
                        throw failure;
                    }
                    provider.emitProviderReady(details);
                    return null;
                })
                .when(provider)
                .initialize(any(), any());
    }

    @Test
    @DisplayName("a second caller waits until the first one has initialized the provider")
    void secondCallerWaits() throws Exception {
        initializeSlowly(null);
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> api.setProviderAndWait("first", provider));
        initializing.await();
        CompletableFuture<ProviderState> second = CompletableFuture.supplyAsync(() -> {
            api.setProviderAndWait("second", provider);
            return api.getClient("second").getProviderState();
        });

        Thread.sleep(100);
        assertThat(second).isNotDone();
        mayFinish.countDown();

        assertThat(second.get()).isEqualTo(ProviderState.READY);
        first.get();
        verify(provider, times(1)).initialize(any(), any());
    }

    @Test
    @DisplayName("a second caller gets the failure of the first one")
    void secondCallerGetsFailure() throws Exception {
        GeneralError failure = new GeneralError("no connection");
        initializeSlowly(failure);
        CompletableFuture<Void> first = CompletableFuture.runAsync(() -> api.setProviderAndWait("first", provider));
        initializing.await();
        CompletableFuture<Void> second = CompletableFuture.runAsync(() -> api.setProviderAndWait("second", provider));
        Thread.sleep(100);
        mayFinish.countDown();

        for (CompletableFuture<Void> caller : List.of(first, second)) {
            assertThatThrownBy(caller::join)
                    .isInstanceOf(CompletionException.class)
                    .hasCause(failure);
        }
    }

    @Test
    @DisplayName("shutdown waits until initialize has ended")
    void shutdownWaitsForInitialize() throws Exception {
        initializeSlowly(null);
        CompletableFuture<Void> caller = CompletableFuture.runAsync(() -> api.setProviderAndWait(provider));
        initializing.await();
        CompletableFuture<Void> shutdown = CompletableFuture.runAsync(api::shutdown);

        Thread.sleep(200);
        verify(provider, never()).shutdown();
        mayFinish.countDown();

        caller.get();
        shutdown.get();
        verify(provider, timeout(1000)).shutdown();
        InOrder order = inOrder(provider);
        order.verify(provider).initialize(any(), any());
        order.verify(provider).shutdown();
    }

    @Test
    @DisplayName("shutdown aborts an initialization that hangs")
    void shutdownAbortsInitialize() throws Exception {
        initializeSlowly(null);
        doAnswer(invocation -> {
                    mayFinish.countDown();
                    return null;
                })
                .when(provider)
                .shutdown();
        FeatureProviderStateManager stateManager = new FeatureProviderStateManager(provider);
        CompletableFuture<Boolean> initialized = CompletableFuture.supplyAsync(() -> {
            try {
                return stateManager.initialize(null, null);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
        initializing.await();

        stateManager.shutdown();

        initialized.get();
        assertThat(stateManager.getState()).isEqualTo(ProviderState.NOT_READY);
    }

    @Test
    @DisplayName("a provider that was shut down is not initialized afterwards")
    void noInitializeAfterShutdown() throws Exception {
        FeatureProviderStateManager stateManager = new FeatureProviderStateManager(provider);
        stateManager.close();

        assertThat(stateManager.initialize(null, null)).isFalse();

        verify(provider, never()).initialize(any(), any());
        assertThat(stateManager.getState()).isEqualTo(ProviderState.NOT_READY);
    }

    @Test
    @DisplayName("a provider can shut the API down inside initialize")
    void shutdownInsideInitialize() throws Exception {
        doAnswer(invocation -> {
                    api.shutdown();
                    return null;
                })
                .when(provider)
                .initialize(any(), any());

        api.setProviderAndWait(provider);

        verify(provider).shutdown();
        assertThat(api.getProvider()).isNotSameAs(provider);
    }
}
