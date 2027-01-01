package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderState;
import dev.openfeature.core.testutils.exception.TestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InitializeBehaviorSpecTest {

    private static final String DOMAIN_NAME = "mydomain";
    private OpenFeatureAPI api;

    @BeforeEach
    void setupTest() {
        this.api = new DefaultOpenFeatureAPI();
        api.setProvider(new NoOpProvider());
    }

    @Nested
    class DefaultProvider {

        @Specification(
                number = "1.1.2.2",
                text = "The `provider mutator` function MUST invoke the `initialize` "
                        + "function on the newly registered provider before using it to resolve flag values.")
        @Test
        @DisplayName("must call initialize function of the newly registered provider before using it for "
                + "flag evaluation")
        void mustCallInitializeFunctionOfTheNewlyRegisteredProviderBeforeUsingItForFlagEvaluation() throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();

            api.setProvider(featureProvider);

            verify(featureProvider, timeout(1000)).initialize(any(), isNull());
        }

        @Specification(
                number = "2.4.1",
                text = "The `provider` MAY define an initialization function which accepts the global "
                        + "`evaluation context` and an optional bound `domain`.")
        @Test
        @DisplayName("must pass null domain when initializing the default provider")
        void mustPassNullDomainWhenInitializingTheDefaultProvider() throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();

            api.setProvider(featureProvider);

            verify(featureProvider, timeout(1000)).initialize(any(), isNull());
        }

        @Specification(
                number = "1.4.10",
                text = "Methods, functions, or operations on the client MUST NOT throw "
                        + "exceptions, or otherwise abnormally terminate. Flag evaluation calls must always return the "
                        + "`default value` in the event of abnormal execution. Exceptions include functions or methods for "
                        + "the purposes for configuration or setup.")
        @Test
        @DisplayName("should catch exception thrown by the provider on initialization")
        void shouldCatchExceptionThrownByTheProviderOnInitialization() throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();
            doThrow(TestException.class).when(featureProvider).initialize(any(), isNull());

            assertThatCode(() -> api.setProvider(featureProvider)).doesNotThrowAnyException();

            verify(featureProvider, timeout(1000)).initialize(any(), isNull());
        }
    }

    @Nested
    class ProviderForNamedClient {

        @Specification(
                number = "1.1.2.2",
                text = "The `provider mutator` function MUST invoke the `initialize`"
                        + " function on the newly registered provider before using it to resolve flag values.")
        @Test
        @DisplayName("must call initialize function of the newly registered named provider before using it "
                + "for flag evaluation")
        void mustCallInitializeFunctionOfTheNewlyRegisteredNamedProviderBeforeUsingItForFlagEvaluation()
                throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();

            api.setProvider(DOMAIN_NAME, featureProvider);

            verify(featureProvider, timeout(1000)).initialize(any(), eq(DOMAIN_NAME));
        }

        @Specification(
                number = "2.4.1",
                text = "The `provider` MAY define an initialization function which accepts the global "
                        + "`evaluation context` and an optional bound `domain`.")
        @Test
        @DisplayName("must pass bound domain when initializing a named provider")
        void mustPassBoundDomainWhenInitializingANamedProvider() throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();

            api.setProvider(DOMAIN_NAME, featureProvider);

            verify(featureProvider, timeout(1000)).initialize(any(), eq(DOMAIN_NAME));
        }

        @Specification(
                number = "1.4.10",
                text = "Methods, functions, or operations on the client MUST NOT throw "
                        + "exceptions, or otherwise abnormally terminate. Flag evaluation calls must always return the "
                        + "`default value` in the event of abnormal execution. Exceptions include functions or methods for "
                        + "the purposes for configuration or setup.")
        @Test
        @DisplayName("should catch exception thrown by the named client provider on initialization")
        void shouldCatchExceptionThrownByTheNamedClientProviderOnInitialization() throws Exception {
            FeatureProvider featureProvider = mock(FeatureProvider.class);
            doReturn(ProviderState.NOT_READY).when(featureProvider).getState();
            doThrow(TestException.class).when(featureProvider).initialize(any(), eq(DOMAIN_NAME));

            assertThatCode(() -> api.setProvider(DOMAIN_NAME, featureProvider)).doesNotThrowAnyException();

            verify(featureProvider, timeout(1000)).initialize(any(), eq(DOMAIN_NAME));
        }
    }
}
