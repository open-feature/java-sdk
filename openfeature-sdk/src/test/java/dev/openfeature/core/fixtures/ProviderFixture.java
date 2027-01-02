package dev.openfeature.core.fixtures;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import dev.openfeature.api.EventProvider;
import java.io.FileNotFoundException;
import lombok.experimental.UtilityClass;

@UtilityClass
public class ProviderFixture {

    public static EventProvider createMockedProvider() {
        EventProvider provider = mock(EventProvider.class);
        return provider;
    }

    public static EventProvider createMockedReadyProvider() {
        EventProvider provider = mock(EventProvider.class);
        return provider;
    }

    public static EventProvider createMockedErrorProvider() throws Exception {
        EventProvider provider = mock(EventProvider.class);
        doThrow(FileNotFoundException.class).when(provider).initialize(any(), nullable(String.class));
        return provider;
    }
}
