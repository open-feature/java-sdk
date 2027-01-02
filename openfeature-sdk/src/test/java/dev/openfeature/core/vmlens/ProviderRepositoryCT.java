package dev.openfeature.core.vmlens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vmlens.api.AllInterleavings;
import com.vmlens.api.Runner;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.core.OpenFeatureAPITestUtil;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Concurrency tests for ProviderRepository shutdown behavior using VMLens.
 *
 * <p>These tests verify that concurrent shutdown operations are safe and produce
 * consistent results regardless of thread interleaving. Tests operate through
 * the public OpenFeatureAPI since ProviderRepository is package-private.
 */
class ProviderRepositoryCT {

    private FeatureProvider createMockedProvider(String name, AtomicInteger shutdownCounter) throws Exception {
        EventProvider provider = mock(EventProvider.class);
        when(provider.getMetadata()).thenReturn(() -> name);
        doAnswer(invocation -> {
                    shutdownCounter.incrementAndGet();
                    return null;
                })
                .when(provider)
                .shutdown();
        doAnswer(invocation -> null).when(provider).initialize(any(), isNull());
        return provider;
    }

    @Test
    void concurrentShutdown_providerShutdownCalledExactlyOnce() throws Exception {
        try (AllInterleavings allInterleavings =
                new AllInterleavings("Concurrent API shutdown - provider called once")) {
            while (allInterleavings.hasNext()) {
                // Fresh state for each interleaving
                AtomicInteger shutdownCount = new AtomicInteger(0);
                FeatureProvider provider = createMockedProvider("test-provider", shutdownCount);
                OpenFeatureAPI api = OpenFeatureAPITestUtil.createAPI();

                // Set provider and wait for initialization to complete
                api.setProviderAndWait(provider);

                // Run concurrent shutdowns through the public API
                Runner.runParallel(api::shutdown, api::shutdown, api::shutdown);

                // INVARIANT: Provider shutdown must be called exactly once
                assertThat(shutdownCount.get())
                        .as("Provider.shutdown() should be called exactly once regardless of thread interleaving")
                        .isEqualTo(1);
            }
        }
    }

    @Test
    void concurrentShutdown_providerShutdownCalledExactlyOnce_duringPendingInit() throws Exception {
        try (AllInterleavings allInterleavings = new AllInterleavings("Shutdown during pending initialization")) {
            while (allInterleavings.hasNext()) {
                AtomicInteger shutdownCount = new AtomicInteger(0);
                FeatureProvider provider = createMockedProvider("test-provider", shutdownCount);
                OpenFeatureAPI api = OpenFeatureAPITestUtil.createAPI();

                // Set provider without waiting - initialization task is pending on executor
                api.setProvider(provider);

                // Shutdown while init task may still be pending
                api.shutdown();

                assertThat(shutdownCount.get())
                        .as("Provider.shutdown() should be called exactly once")
                        .isEqualTo(1);
            }
        }
    }

    @Test
    void setProviderDuringShutdown_eitherSucceedsOrThrows() throws Exception {
        try (AllInterleavings allInterleavings = new AllInterleavings("setProvider racing with shutdown")) {
            while (allInterleavings.hasNext()) {
                // Fresh state for each interleaving
                AtomicInteger provider1ShutdownCount = new AtomicInteger(0);
                AtomicInteger provider2ShutdownCount = new AtomicInteger(0);
                FeatureProvider provider1 = createMockedProvider("provider-1", provider1ShutdownCount);
                FeatureProvider provider2 = createMockedProvider("provider-2", provider2ShutdownCount);
                OpenFeatureAPI api = OpenFeatureAPITestUtil.createAPI();

                // Set initial provider
                api.setProviderAndWait(provider1);

                // Track outcomes
                AtomicInteger setProviderSucceeded = new AtomicInteger(0);
                AtomicInteger setProviderFailed = new AtomicInteger(0);

                Runner.runParallel(api::shutdown, () -> {
                    try {
                        api.setProvider(provider2);
                        setProviderSucceeded.incrementAndGet();
                    } catch (IllegalStateException e) {
                        if (e.getMessage().contains("shutting down")) {
                            setProviderFailed.incrementAndGet();
                        } else {
                            throw e;
                        }
                    }
                });

                // INVARIANT: setProvider must have exactly one outcome
                int totalOutcomes = setProviderSucceeded.get() + setProviderFailed.get();
                assertThat(totalOutcomes)
                        .as("setProvider must have exactly one outcome (success or failure)")
                        .isEqualTo(1);

                // INVARIANT: Original provider should always be shut down
                assertThat(provider1ShutdownCount.get())
                        .as("Original provider should be shut down exactly once")
                        .isEqualTo(1);
            }
        }
    }

    @Test
    void concurrentShutdown_multipleProvidersShutdownExactlyOnce() throws Exception {
        try (AllInterleavings allInterleavings = new AllInterleavings("Concurrent shutdown - multiple providers")) {
            while (allInterleavings.hasNext()) {
                AtomicInteger provider1ShutdownCount = new AtomicInteger(0);
                AtomicInteger provider2ShutdownCount = new AtomicInteger(0);

                FeatureProvider provider1 = createMockedProvider("provider-1", provider1ShutdownCount);
                FeatureProvider provider2 = createMockedProvider("provider-2", provider2ShutdownCount);

                OpenFeatureAPI api = OpenFeatureAPITestUtil.createAPI();

                // Register providers to named domains
                api.setProviderAndWait("domain-1", provider1);
                api.setProviderAndWait("domain-2", provider2);

                // Run concurrent shutdowns
                Runner.runParallel(api::shutdown, api::shutdown);

                // INVARIANT: Each provider shut down exactly once
                assertThat(provider1ShutdownCount.get())
                        .as("Provider 1 shutdown count")
                        .isEqualTo(1);
                assertThat(provider2ShutdownCount.get())
                        .as("Provider 2 shutdown count")
                        .isEqualTo(1);
            }
        }
    }

    @Test
    void concurrentRegistrationToSameDomain_exactlyOneBoundAndLoserShutDown() throws Exception {
        final String domain = "domain-1";
        try (AllInterleavings allInterleavings = new AllInterleavings("Concurrent registration to the same domain")) {
            while (allInterleavings.hasNext()) {
                AtomicInteger provider1ShutdownCount = new AtomicInteger(0);
                AtomicInteger provider2ShutdownCount = new AtomicInteger(0);
                FeatureProvider provider1 = createMockedProvider("provider-1", provider1ShutdownCount);
                FeatureProvider provider2 = createMockedProvider("provider-2", provider2ShutdownCount);
                OpenFeatureAPI api = OpenFeatureAPITestUtil.createAPI();

                // two different providers race to bind to the same domain
                Runner.runParallel(
                        () -> api.setProviderAndWait(domain, provider1),
                        () -> api.setProviderAndWait(domain, provider2));

                // the domain resolves to exactly one of the two providers
                FeatureProvider bound = api.getProvider(domain);
                assertThat(bound).isIn(provider1, provider2);

                // the provider that lost the race is shut down exactly once; the winner is left running
                AtomicInteger winner = bound == provider1 ? provider1ShutdownCount : provider2ShutdownCount;
                AtomicInteger loser = bound == provider1 ? provider2ShutdownCount : provider1ShutdownCount;
                assertThat(loser.get())
                        .as("Losing provider shut down exactly once")
                        .isEqualTo(1);
                assertThat(winner.get()).as("Winning provider not shut down").isZero();
            }
        }
    }
}
