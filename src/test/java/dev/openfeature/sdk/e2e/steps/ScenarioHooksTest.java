package dev.openfeature.sdk.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.NoOpTransactionContextPropagator;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.e2e.ContextStoringProvider;
import dev.openfeature.sdk.e2e.MockHook;
import dev.openfeature.sdk.e2e.State;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScenarioHooksTest {

    @BeforeEach
    void resetBefore() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @AfterEach
    void resetAfter() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @Test
    void apiContextAndHooksDoNotLeakAcrossScenarios() {
        State stateA = new State();
        ContextSteps stepsA = new ContextSteps(stateA);
        stepsA.setup();
        stepsA.aContextWithKeyAndValueIsAddedToTheLevel("key", "value", "API");
        stepsA.aContextWithKeyAndValueIsAddedToTheLevel("txKey", "txValue", "Transaction");
        OpenFeatureAPI.getInstance().addHooks(new MockHook());
        new ScenarioHooks().cleanupOpenFeatureApi();

        assertThat(OpenFeatureAPI.getInstance().getTransactionContextPropagator())
                .isInstanceOf(NoOpTransactionContextPropagator.class);

        State stateB = new State();
        new ScenarioHooks().resetOpenFeatureApi();
        ContextSteps stepsB = new ContextSteps(stateB);
        stepsB.setup();
        stepsB.someFlagWasEvaluated();

        EvaluationContext evaluatedContext = ((ContextStoringProvider) stateB.provider).getEvaluationContext();
        assertThat(evaluatedContext.getValue("key")).isNull();
        assertThat(OpenFeatureAPI.getInstance().getEvaluationContext().isEmpty())
                .isTrue();
        assertThat(OpenFeatureAPI.getInstance().getHooks()).isEmpty();
    }
}
