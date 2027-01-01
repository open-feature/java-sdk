package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.openfeature.api.spi.ProviderEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventProviderTest {

    private final ProviderEventDetails details = ProviderEventDetails.builder().build();

    private TestEventProvider eventProvider;
    private ProviderEventListener listener;

    @BeforeEach
    void setup() {
        eventProvider = new TestEventProvider();
        listener = mock(ProviderEventListener.class);
    }

    @Test
    @DisplayName("should hand events to the attached listener")
    void emitsEventsWhenAttached() {
        eventProvider.attach(listener);

        emitAll();

        verify(listener, times(2)).onEvent(ProviderEvent.PROVIDER_READY, details);
        verify(listener).onEvent(ProviderEvent.PROVIDER_CONFIGURATION_CHANGED, details);
        verify(listener).onEvent(ProviderEvent.PROVIDER_STALE, details);
        verify(listener).onEvent(ProviderEvent.PROVIDER_ERROR, details);
    }

    @Test
    @DisplayName("should return the awaitable of the listener")
    void returnsAwaitableOfListener() {
        Awaitable awaitable = mock(Awaitable.class);
        when(listener.onEvent(ProviderEvent.PROVIDER_READY, details)).thenReturn(awaitable);
        eventProvider.attach(listener);

        assertThat(eventProvider.emitProviderReady(details)).isSameAs(awaitable);
    }

    @Test
    @DisplayName("should do nothing with emitters if no listener attached")
    void doesNotEmitsEventsWhenNotAttached() {
        emitAll();

        verify(listener, never()).onEvent(any(), any());
        assertThat(eventProvider.emitProviderReady(details)).isSameAs(Awaitable.FINISHED);
    }

    @Test
    @DisplayName("should drop events after the listener was detached")
    void doesNotEmitEventsWhenDetached() {
        eventProvider.attach(listener);
        eventProvider.detach();

        emitAll();

        verify(listener, never()).onEvent(any(), any());
    }

    @Test
    @DisplayName("should throw if a second listener is attached")
    void throwsWhenSecondListenerAttached() {
        eventProvider.attach(listener);
        ProviderEventListener second = mock(ProviderEventListener.class);
        assertThrows(IllegalStateException.class, () -> eventProvider.attach(second));
    }

    private void emitAll() {
        eventProvider.emit(ProviderEvent.PROVIDER_READY, details);
        eventProvider.emitProviderReady(details);
        eventProvider.emitProviderConfigurationChanged(details);
        eventProvider.emitProviderStale(details);
        eventProvider.emitProviderError(details);
    }

    static class TestEventProvider extends EventProvider {

        private static final String NAME = "TestEventProvider";

        @Override
        public Metadata getMetadata() {
            return () -> NAME;
        }

        @Override
        public ProviderEvaluation<Boolean> getBooleanEvaluation(
                String key, Boolean defaultValue, EvaluationContext ctx) {
            throw new UnsupportedOperationException("Unimplemented method 'getBooleanEvaluation'");
        }

        @Override
        public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
            throw new UnsupportedOperationException("Unimplemented method 'getStringEvaluation'");
        }

        @Override
        public ProviderEvaluation<Integer> getIntegerEvaluation(
                String key, Integer defaultValue, EvaluationContext ctx) {
            throw new UnsupportedOperationException("Unimplemented method 'getIntegerEvaluation'");
        }

        @Override
        public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
            throw new UnsupportedOperationException("Unimplemented method 'getDoubleEvaluation'");
        }

        @Override
        public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
            throw new UnsupportedOperationException("Unimplemented method 'getObjectEvaluation'");
        }
    }
}
