package dev.openfeature.sdk.e2e.steps;

import dev.openfeature.sdk.OpenFeatureAPI;
import io.cucumber.java.After;
import io.cucumber.java.Before;

public class ScenarioHooks {
    @Before
    public void resetOpenFeatureApi() {
        OpenFeatureAPI.getInstance().shutdown();
    }

    @After
    public void cleanupOpenFeatureApi() {
        OpenFeatureAPI.getInstance().shutdown();
    }
}
