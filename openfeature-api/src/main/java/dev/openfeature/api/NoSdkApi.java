package dev.openfeature.api;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * The API without an SDK. Libraries can use it as usual and get their default values. Hooks, event handlers and
 * contexts are ignored, because nothing is there that would use them. A provider would be ignored as well, and that
 * is a mistake in the setup of the application, so it fails.
 */
final class NoSdkApi implements OpenFeatureAPI {

    private static final TransactionContextPropagator NO_TRANSACTION_CONTEXT = new TransactionContextPropagator() {
        @Override
        public EvaluationContext getTransactionContext() {
            return ImmutableContext.EMPTY;
        }

        @Override
        public void setTransactionContext(EvaluationContext evaluationContext) {}
    };

    private static IllegalStateException noSdk() {
        return new IllegalStateException(
                "Can't set a provider, no OpenFeature SDK is on the class path. " + InstalledSdk.HINT);
    }

    @Override
    public void setProvider(FeatureProvider provider) {
        throw noSdk();
    }

    @Override
    public void setProvider(String domain, FeatureProvider provider) {
        throw noSdk();
    }

    @Override
    public void setProviderAndWait(FeatureProvider provider) {
        throw noSdk();
    }

    @Override
    public void setProviderAndWait(String domain, FeatureProvider provider) {
        throw noSdk();
    }

    @Override
    public FeatureProvider getProvider() {
        return NoSdkProvider.INSTANCE;
    }

    @Override
    public FeatureProvider getProvider(String domain) {
        return NoSdkProvider.INSTANCE;
    }

    @Override
    public Metadata getProviderMetadata() {
        return NoSdkProvider.INSTANCE.getMetadata();
    }

    @Override
    public Metadata getProviderMetadata(String domain) {
        return NoSdkProvider.INSTANCE.getMetadata();
    }

    @Override
    public Client getClient() {
        return new NoSdkClient(null);
    }

    @Override
    public Client getClient(String domain) {
        return new NoSdkClient(domain);
    }

    @Override
    public Client getClient(String domain, String version) {
        return new NoSdkClient(domain);
    }

    @Override
    public OpenFeatureAPI setEvaluationContext(EvaluationContext evaluationContext) {
        return this;
    }

    @Override
    public EvaluationContext getEvaluationContext() {
        return null;
    }

    @Override
    public TransactionContextPropagator getTransactionContextPropagator() {
        return NO_TRANSACTION_CONTEXT;
    }

    @Override
    public void setTransactionContextPropagator(TransactionContextPropagator transactionContextPropagator) {}

    @Override
    public void setTransactionContext(EvaluationContext evaluationContext) {}

    @Override
    public void addHooks(Hook... hooks) {}

    @Override
    public List<Hook> getHooks() {
        return Collections.emptyList();
    }

    @Override
    public void clearHooks() {}

    @Override
    public void shutdown() {}

    @Override
    public OpenFeatureAPI onProviderReady(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public OpenFeatureAPI onProviderConfigurationChanged(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public OpenFeatureAPI onProviderStale(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public OpenFeatureAPI onProviderError(Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public OpenFeatureAPI on(ProviderEvent event, Consumer<EventDetails> handler) {
        return this;
    }

    @Override
    public OpenFeatureAPI removeHandler(ProviderEvent event, Consumer<EventDetails> handler) {
        return this;
    }
}
