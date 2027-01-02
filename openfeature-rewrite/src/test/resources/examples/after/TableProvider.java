import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.Reason;
import dev.openfeature.api.Value;
import dev.openfeature.api.exceptions.FlagNotFoundError;
import java.util.Map;
import java.util.function.Function;

class TableProvider implements FeatureProvider {
    private final Map<String, String> table;

    TableProvider(Map<String, String> table) {
        this.table = table;
    }

    @Override
    public Metadata getMetadata() {
        return () -> "table";
    }

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        return find(key, Boolean::valueOf);
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        return find(key, text -> text);
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        return find(key, Integer::valueOf);
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        return find(key, Double::valueOf);
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        return find(key, Value::new);
    }

    private <T> ProviderEvaluation<T> find(String key, Function<String, T> parse) {
        if (!table.containsKey(key)) {
            throw new FlagNotFoundError("no flag " + key);
        }
        ProviderEvaluation<T> evaluation = ProviderEvaluation.<T>builder()
                .value(parse.apply(table.get(key)))
                .reason(Reason.STATIC.toString())
                .build();
        return evaluation;
    }
}
