package dev.openfeature.core.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.openfeature.api.ProviderState;
import dev.openfeature.core.OpenFeatureAPI;
import dev.openfeature.core.e2e.State;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class E2ENotReadyProviderTest {

    @BeforeEach
    void resetBefore() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @AfterEach
    void resetAfter() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @Test
    void notReadyProviderShutdownDoesNotLeakOrSpinThreads() throws Exception {
        Set<Long> baselineThreadIds = aliveProviderThreadIds();
        State state = new State();
        new ProviderSteps(state).a_provider_with_status("not ready");
        assertThat(state.client.getProviderState()).isEqualTo(ProviderState.NOT_READY);

        long startNanos = System.nanoTime();
        OpenFeatureAPI.getInstance().shutdown();
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

        assertThat(elapsedMillis).isLessThan(2500L);
        await().atMost(1, TimeUnit.SECONDS).untilAsserted(() -> {
            Set<Long> leakedThreadIds = aliveProviderThreadIds();
            leakedThreadIds.removeAll(baselineThreadIds);
            assertThat(leakedThreadIds).isEmpty();
        });
    }

    private static Set<Long> aliveProviderThreadIds() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(Thread::isAlive)
                .filter(thread -> thread.getName().startsWith("openfeature-provider-thread"))
                .map(Thread::getId)
                .collect(Collectors.toSet());
    }
}
