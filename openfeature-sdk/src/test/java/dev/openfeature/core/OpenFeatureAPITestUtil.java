package dev.openfeature.core;

import dev.openfeature.api.OpenFeatureAPI;

public class OpenFeatureAPITestUtil {

    private OpenFeatureAPITestUtil() {}

    public static OpenFeatureAPI createAPI() {
        return new DefaultOpenFeatureAPI();
    }
}
