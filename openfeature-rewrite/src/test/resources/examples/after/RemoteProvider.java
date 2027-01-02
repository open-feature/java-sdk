import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.ProviderEventDetails;

abstract class RemoteProvider extends EventProvider {
    // OpenFeature 2.0: emit PROVIDER_ERROR before initialize() throws, with the code PROVIDER_FATAL if it can't recover
    @Override
    public void initialize(EvaluationContext ctx) throws Exception {
        connect(ctx);
        this.emitProviderReady(ProviderEventDetails.builder().build());
    }

    abstract void connect(EvaluationContext ctx) throws Exception;
}
