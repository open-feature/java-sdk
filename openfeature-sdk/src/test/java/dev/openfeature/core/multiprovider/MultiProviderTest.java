package dev.openfeature.core.multiprovider;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.MutableContext;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.Value;
import dev.openfeature.api.exceptions.FlagNotFoundError;
import dev.openfeature.api.exceptions.GeneralError;
import dev.openfeature.core.providers.memory.InMemoryProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class MultiProviderTest extends BaseStrategyTest {

    @Test
    void shouldInitializeWithEmptyProvidersList() {
        MultiProvider multiProvider = new MultiProvider(new ArrayList<>());
        assertDoesNotThrow(() -> multiProvider.initialize(null));
        assertNotNull(multiProvider.getMetadata());
        assertEquals(MultiProvider.getNAME(), multiProvider.getMetadata().name());
    }

    @SneakyThrows
    @Test
    void shouldInitializeSuccessfully() {
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(mockProvider1);
        providers.add(mockProvider2);
        Strategy strategy = mock(Strategy.class);
        MultiProvider multiProvider = new MultiProvider(providers, strategy);
        multiProvider.initialize(null);

        MultiProviderMetadata metadata = (MultiProviderMetadata) multiProvider.getMetadata();
        List<Metadata> list = metadata.originalMetadata();
        assertTrue(list.contains(mockMetaData1));
        assertTrue(list.contains(mockMetaData2));
        assertEquals("multiprovider", multiProvider.getMetadata().name());
    }

    @SneakyThrows
    @Test
    void singleArgInitializeForwardsNullDomainToChildren() {
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(mockProvider1);
        providers.add(mockProvider2);
        MultiProvider multiProvider = new MultiProvider(providers);

        multiProvider.initialize(null);

        verify(mockProvider1).initialize(isNull(), isNull());
        verify(mockProvider2).initialize(isNull(), isNull());
    }

    @SneakyThrows
    @Test
    void forwardsDomainToChildProviderInitialize() {
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(mockProvider1);
        providers.add(mockProvider2);
        MultiProvider multiProvider = new MultiProvider(providers);
        EvaluationContext context = new MutableContext().add("targetingKey", "user");

        multiProvider.initialize(context, "my-domain");

        verify(mockProvider1).initialize(same(context), eq("my-domain"));
        verify(mockProvider2).initialize(same(context), eq("my-domain"));
    }

    @SneakyThrows
    @Test
    void forwardsDomainToLegacySingleArgChildProvidersWithoutError() {
        InMemoryProvider legacyProvider1 = new InMemoryProvider(Map.of()) {
            @Override
            public Metadata getMetadata() {
                return () -> "legacy-provider-1";
            }
        };
        InMemoryProvider legacyProvider2 = new InMemoryProvider(Map.of()) {
            @Override
            public Metadata getMetadata() {
                return () -> "legacy-provider-2";
            }
        };
        MultiProvider multiProvider = new MultiProvider(List.of(legacyProvider1, legacyProvider2));
        EvaluationContext context = new MutableContext().add("targetingKey", "user");

        multiProvider.initialize(context, "my-domain");

        // they would throw a ProviderNotReadyError
        assertThrows(FlagNotFoundError.class, () -> legacyProvider1.getBooleanEvaluation("flag", true, context));
        assertThrows(FlagNotFoundError.class, () -> legacyProvider2.getBooleanEvaluation("flag", true, context));
    }

    @SneakyThrows
    @Test
    void shouldHandleInitializationFailure() {
        doThrow(new GeneralError()).when(mockProvider1).initialize(any(), isNull());
        doThrow(new GeneralError()).when(mockProvider1).shutdown();
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(mockProvider1);
        providers.add(mockProvider2);
        Strategy strategy = mock(Strategy.class);
        MultiProvider multiProvider = new MultiProvider(providers, strategy);
        assertThrows(ExecutionException.class, () -> multiProvider.initialize(null));
        assertDoesNotThrow(multiProvider::shutdown);
    }

    @SneakyThrows
    @Test
    void continuesWhenShutdownFailsAfterInitializeFailure() {
        doThrow(new GeneralError()).when(mockProvider1).initialize(any(), isNull());
        MultiProvider multiProvider = spy(new MultiProvider(List.of(mockProvider1)));
        doThrow(new RuntimeException("shutdown failed")).when(multiProvider).shutdown();

        assertThrows(ExecutionException.class, () -> multiProvider.initialize(null));

        verify(multiProvider).shutdown();
    }

    @Test
    void shouldHandleDuplicateProviderNames() {
        when(mockProvider1.getMetadata()).thenReturn(() -> "provider");
        when(mockProvider2.getMetadata()).thenReturn(() -> "provider");
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(mockProvider1);
        providers.add(mockProvider2);
        assertDoesNotThrow(() -> new MultiProvider(providers).initialize(null));
    }

    @Test
    void shouldRejectNullStrategyInTwoArgConstructor() {
        List<FeatureProvider> providers = new ArrayList<>();
        providers.add(mockProvider1);

        assertThrows(NullPointerException.class, () -> new MultiProvider(providers, null));
    }

    @SneakyThrows
    @Test
    void shouldRetrieveCorrectMetadataName() {
        List<FeatureProvider> providers = new ArrayList<>();
        providers.add(mockProvider1);
        Strategy mockStrategy = mock(Strategy.class);
        MultiProvider multiProvider = new MultiProvider(providers, mockStrategy);
        multiProvider.initialize(null);
        MultiProviderMetadata metadata = (MultiProviderMetadata) multiProvider.getMetadata();
        List<Metadata> list = metadata.originalMetadata();
        assertTrue(list.contains(mockMetaData1));
    }

    @SneakyThrows
    @Test
    void shouldUseDefaultFirstMatchStrategy() {
        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(inMemoryProvider1);
        providers.add(inMemoryProvider2);
        MultiProvider multiProvider = new MultiProvider(providers);
        multiProvider.initialize(null);
        assertEquals(true, multiProvider.getBooleanEvaluation("b1", false, null).value());
        assertEquals(1, multiProvider.getIntegerEvaluation("i1", 0, null).value());
        assertEquals(1.0, multiProvider.getDoubleEvaluation("d1", 0.0, null).value());
        assertEquals("str1", multiProvider.getStringEvaluation("s1", "", null).value());
        assertEquals(
                "v1",
                multiProvider.getObjectEvaluation("o1", null, null).value().asString());

        ProviderEvaluation<String> providerEvaluation = multiProvider.getStringEvaluation("non-existing", "", null);
        assertEquals(ErrorCode.FLAG_NOT_FOUND, providerEvaluation.errorCode());
        assertEquals(
                "Flag not found in any provider. Provider errors: ["
                        + "old-provider: FLAG_NOT_FOUND (flag non-existing not found), "
                        + "new-provider: FLAG_NOT_FOUND (flag non-existing not found)]",
                providerEvaluation.errorMessage());
    }

    @SneakyThrows
    @Test
    void shouldWorkWithCustomStrategy() {
        Strategy customStrategy = new Strategy() {
            final FirstMatchStrategy fallbackStrategy = new FirstMatchStrategy();

            @Override
            public <T> ProviderEvaluation<T> evaluate(
                    List<FeatureProvider> providers,
                    String key,
                    T defaultValue,
                    EvaluationContext ctx,
                    Function<FeatureProvider, ProviderEvaluation<T>> providerFunction) {

                Value contextProvider = null;
                if (ctx != null) {
                    contextProvider = ctx.getValue("provider");
                }

                if (contextProvider != null && "new-provider".equals(contextProvider.asString())) {
                    return providerFunction.apply(providers.stream()
                            .filter(p -> "new-provider".equals(p.getMetadata().name()))
                            .findFirst()
                            .orElseThrow());
                }
                return fallbackStrategy.evaluate(providers, key, defaultValue, ctx, providerFunction);
            }
        };

        List<FeatureProvider> providers = new ArrayList<>(2);
        providers.add(inMemoryProvider1);
        providers.add(inMemoryProvider2);
        MultiProvider multiProvider = new MultiProvider(providers, customStrategy);
        multiProvider.initialize(null);
        EvaluationContext context = new MutableContext().add("provider", "new-provider");
        assertEquals(
                false, multiProvider.getBooleanEvaluation("b1", true, context).value());
        assertEquals(true, multiProvider.getBooleanEvaluation("b1", true, null).value());
    }

    @SneakyThrows
    @Test
    void shouldSupportAllEvaluationTypes() {
        List<FeatureProvider> providers = new ArrayList<>(1);
        providers.add(inMemoryProvider1);
        MultiProvider multiProvider = new MultiProvider(providers);
        multiProvider.initialize(null);
        assertNotNull(multiProvider.getBooleanEvaluation("b1", false, null));
        assertNotNull(multiProvider.getIntegerEvaluation("i1", 0, null));
        assertNotNull(multiProvider.getDoubleEvaluation("d1", 0.0, null));
        assertNotNull(multiProvider.getStringEvaluation("s1", "", null));
        assertNotNull(multiProvider.getObjectEvaluation("o1", null, null));
    }
}
