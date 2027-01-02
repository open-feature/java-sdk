package dev.openfeature.core.fixtures;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import dev.openfeature.api.FeatureProvider;
import java.io.FileNotFoundException;
import lombok.experimental.UtilityClass;

@UtilityClass
public class ProviderFixture {

    public static FeatureProvider createMockedProvider() {
        FeatureProvider provider = mock(FeatureProvider.class);
        return provider;
    }

    public static FeatureProvider createMockedReadyProvider() {
        FeatureProvider provider = mock(FeatureProvider.class);
        return provider;
    }

    public static FeatureProvider createMockedErrorProvider() throws Exception {
        FeatureProvider provider = mock(FeatureProvider.class);
        doThrow(FileNotFoundException.class).when(provider).initialize(any(), nullable(String.class));
        return provider;
    }
}
