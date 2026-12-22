package dev.openfeature.sdk.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.e2e.State;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class E2EProviderStateTransitionTest {

    @BeforeEach
    void resetBefore() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @AfterEach
    void resetAfter() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @Test
    void errorStaleAndFatalProvidersTransitionDeterministically() throws Exception {
        for (int i = 0; i < 20; i++) {
            State errorState = new State();
            new ProviderSteps(errorState).a_provider_with_status("error");
            assertThat(errorState.client.getProviderState()).isEqualTo(ProviderState.ERROR);
            OpenFeatureAPI.getInstance().shutdown();

            State staleState = new State();
            new ProviderSteps(staleState).a_provider_with_status("stale");
            assertThat(staleState.client.getProviderState()).isEqualTo(ProviderState.STALE);
            OpenFeatureAPI.getInstance().shutdown();

            AtomicInteger readyEvents = new AtomicInteger();
            OpenFeatureAPI.getInstance().onProviderReady(details -> readyEvents.incrementAndGet());
            State fatalState = new State();
            new ProviderSteps(fatalState).a_provider_with_status("fatal");
            assertThat(fatalState.client.getProviderState()).isEqualTo(ProviderState.FATAL);
            assertThat(readyEvents.get()).isZero();
            OpenFeatureAPI.getInstance().shutdown();
            assertThat(readyEvents.get()).isZero();
        }
    }
}
