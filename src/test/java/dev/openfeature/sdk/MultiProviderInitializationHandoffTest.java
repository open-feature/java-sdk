package dev.openfeature.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.exceptions.GeneralError;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import dev.openfeature.sdk.multiprovider.MultiProvider;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Timeout(10)
class MultiProviderInitializationHandoffTest {
    private static final ProviderEventDetails EMPTY =
            ProviderEventDetails.builder().build();

    @ParameterizedTest
    @CsvSource({"true,true", "true,false", "false,true", "false,false"})
    void recoveryBeforeInitializationCatchSurvivesWithoutDuplicateError(boolean fatal, boolean waitForInit)
            throws Exception {
        OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
        ProviderRepository repository = new ProviderRepository(api);
        OpenFeatureError failure = fatal ? new FatalError("startup failed") : new GeneralError("startup failed");
        InMemoryProvider child = new InMemoryProvider(Map.of()) {
            @Override
            public void initialize(EvaluationContext context) {
                throw failure;
            }
        };
        List<ProviderEvent> delivered = new CopyOnWriteArrayList<>();
        CountDownLatch recovered = new CountDownLatch(1);
        MultiProvider multi = new MultiProvider(List.of(child)) {
            @Override
            public void initialize(EvaluationContext context, String domain) throws Exception {
                try {
                    super.initialize(context, domain);
                } catch (Exception error) {
                    // Force recovery after the aggregate snapshot and before the SDK catch.
                    child.emitProviderReady(EMPTY).await();
                    // A queued configuration event is a barrier after the recovery delivery.
                    emitProviderConfigurationChanged(EMPTY).await();
                    assertEquals(ProviderState.READY, repository.getProviderState());
                    recovered.countDown();
                    throw error;
                }
            }
        };
        multi.addEventObserver((event, details) -> delivered.add(event));
        AtomicInteger automaticErrors = new AtomicInteger();
        Runnable register = () -> repository.setProvider(
                multi,
                provider -> {},
                provider -> {},
                provider -> {},
                (provider, error) -> {
                    automaticErrors.incrementAndGet();
                    if (waitForInit) {
                        throw error;
                    }
                },
                waitForInit);
        try {
            if (waitForInit) {
                assertThrows(OpenFeatureError.class, register::run);
            } else {
                register.run();
            }
            FeatureProviderStateManager manager = repository.getFeatureProviderStateManager();
            assertTrue(recovered.await(1, TimeUnit.SECONDS));
            // Drain asynchronous initialization and delivery before checking state and notification counts.
            repository.shutdown();
            assertEquals(ProviderState.READY, manager.getState());
            assertEquals(0, automaticErrors.get());
            assertEquals(
                    List.of(
                            ProviderEvent.PROVIDER_ERROR,
                            ProviderEvent.PROVIDER_READY,
                            ProviderEvent.PROVIDER_CONFIGURATION_CHANGED),
                    delivered);
        } finally {
            repository.shutdown();
            api.shutdown();
        }
    }
}
