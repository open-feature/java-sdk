import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FeatureProvider;

abstract class RemoteProvider implements FeatureProvider {
    @Override
    public void initialize(EvaluationContext ctx) throws Exception {
        connect(ctx);
    }

    abstract void connect(EvaluationContext ctx) throws Exception;
}
