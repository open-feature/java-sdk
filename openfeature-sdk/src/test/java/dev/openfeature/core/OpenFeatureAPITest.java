package dev.openfeature.core;

import static dev.openfeature.api.ProviderEvent.PROVIDER_CONFIGURATION_CHANGED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.openfeature.api.Client;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.ImmutableContext;
import dev.openfeature.api.MutableTrackingEventDetails;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.ProviderState;
import dev.openfeature.core.testutils.testProvider.TestProvider;
import java.util.HashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OpenFeatureAPITest {

    private static final String DOMAIN_NAME = "my domain";

    private OpenFeatureAPI api;

    @BeforeEach
    void setupTest() {
        api = new DefaultOpenFeatureAPI();
    }

    @Test
    void namedProviderTest() {
        var provider = TestProvider.builder().initsToReady();
        api.setProviderAndWait("namedProviderTest", provider);

        assertThat(provider.getMetadata().getName())
                .isEqualTo(api.getProviderMetadata("namedProviderTest").getName());
    }

    @Specification(
            number = "1.1.3",
            text =
                    "The API MUST provide a function to bind a given provider to one or more clients using a domain. If the domain already has a bound provider, it is overwritten with the new mapping.")
    @Test
    void namedProviderOverwrittenTest() {
        String domain = "namedProviderOverwrittenTest";
        var provider1 = TestProvider.builder().withName("provider1").initsToReady();
        var provider2 = TestProvider.builder().withName("provider2").initsToReady();
        api.setProviderAndWait(domain, provider1);
        api.setProviderAndWait(domain, provider2);

        assertThat(api.getProvider(domain).getMetadata().getName())
                .isEqualTo(provider2.getMetadata().getName());
    }

    @Test
    void providerToMultipleNames() throws Exception {
        var inMemAsEventingProvider = TestProvider.builder().initsToReady();
        var noOpAsNonEventingProvider = TestProvider.builder().initsToReady();

        // register same provider for multiple names & as default provider
        api.setProviderAndWait(inMemAsEventingProvider);
        api.setProviderAndWait("clientA", inMemAsEventingProvider);
        api.setProviderAndWait("clientB", inMemAsEventingProvider);
        api.setProviderAndWait("clientC", noOpAsNonEventingProvider);
        api.setProviderAndWait("clientD", noOpAsNonEventingProvider);

        assertEquals(inMemAsEventingProvider, api.getProvider());
        assertEquals(inMemAsEventingProvider, api.getProvider("clientA"));
        assertEquals(inMemAsEventingProvider, api.getProvider("clientB"));
        assertEquals(noOpAsNonEventingProvider, api.getProvider("clientC"));
        assertEquals(noOpAsNonEventingProvider, api.getProvider("clientD"));
    }

    @Test
    void settingDefaultProviderToNullErrors() {
        assertThatCode(() -> api.setProvider(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void settingDomainProviderToNullErrors() {
        assertThatCode(() -> api.setProvider(DOMAIN_NAME, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void settingTransactionalContextPropagatorToNullErrors() {
        assertThatCode(() -> api.setTransactionContextPropagator(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void setEvaluationContextShouldAllowChaining() {
        OpenFeatureClient client = new OpenFeatureClient(new DefaultOpenFeatureAPI(), "name", "version");
        EvaluationContext ctx = new ImmutableContext("targeting key", new HashMap<>());
        OpenFeatureClient result = client.setEvaluationContext(ctx);
        assertEquals(client, result);
    }

    @Test
    void getStateReturnsTheStateOfTheAppropriateProvider() throws Exception {
        String domain = "namedProviderOverwrittenTest";
        var provider1 = TestProvider.builder().initsToReady();
        var provider2 = TestProvider.builder().initsToReady();
        api.setProviderAndWait(domain, provider1);
        api.setProviderAndWait(domain, provider2);

        provider2.initialize(null);

        assertThat(api.getClient(domain).getProviderState()).isEqualTo(ProviderState.READY);
    }

    @Test
    void featureProviderTrackIsCalled() throws Exception {
        FeatureProvider featureProvider = mock(FeatureProvider.class);
        api.setProviderAndWait(featureProvider);

        api.getClient().track("track-event", new ImmutableContext(), new MutableTrackingEventDetails(22.2f));

        verify(featureProvider).initialize(any(), isNull());
        verify(featureProvider, times(2)).getMetadata();
        verify(featureProvider).track(any(), any(), any());
    }

    @Test
    @DisplayName(
            "Domainless provider initialized after domain provider - OnConfigurationChanged handlers are invoked for both providers after emitting PROVIDER_CONFIGURATION_CHANGED")
    void onConfigurationChangedAreCalledForDomainlessAndDomainProviders() throws InterruptedException {
        EventProvider domainlessFeatureProvider = spy(EventProvider.class);
        EventProvider featureProvider = spy(EventProvider.class);

        Client domainlessClient = api.getClient();
        Client client = api.getClient("domain");

        CountDownLatch domainlessLatch = new CountDownLatch(1);
        CountDownLatch latch = new CountDownLatch(1);

        domainlessClient.onProviderConfigurationChanged(eventDetails -> domainlessLatch.countDown());
        client.onProviderConfigurationChanged(eventDetails -> latch.countDown());

        api.setProviderAndWait("domain", featureProvider);
        api.setProviderAndWait(domainlessFeatureProvider);

        featureProvider.emit(PROVIDER_CONFIGURATION_CHANGED, mock(ProviderEventDetails.class));
        domainlessFeatureProvider.emit(PROVIDER_CONFIGURATION_CHANGED, mock(ProviderEventDetails.class));

        boolean domainlessCompleted = domainlessLatch.await(5, TimeUnit.SECONDS);
        assertTrue(
                domainlessCompleted,
                "onProviderConfigurationChanged was not be invoked for a client with default domain");

        boolean completed = latch.await(5, TimeUnit.SECONDS);
        assertTrue(completed, "onProviderConfigurationChanged was not be invoked for a client with domain 'domain'");
    }
}
