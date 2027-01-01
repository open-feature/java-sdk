package dev.openfeature.api;

/**
 * Stands in for the provider when there is no SDK: resolves every flag to its default value.
 */
final class NoSdkProvider implements FeatureProvider {
    static final NoSdkProvider INSTANCE = new NoSdkProvider();

    private NoSdkProvider() {}

    private static <T> ProviderEvaluation<T> defaultOf(T defaultValue) {
        return ProviderEvaluation.<T>builder()
                .value(defaultValue)
                .reason(Reason.DEFAULT.toString())
                .build();
    }

    @Override
    public Metadata getMetadata() {
        return () -> "No OpenFeature SDK";
    }

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }

    @Override
    public ProviderEvaluation<Long> getLongEvaluation(String key, Long defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        return defaultOf(defaultValue);
    }
}
