import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.ProviderEventDetails;

abstract class RemoteProvider extends EventProvider {
    @Override
    public void initialize(EvaluationContext ctx) throws Exception {
        try {
            connect(ctx);
        } catch (Exception e) {
            emitProviderError(ProviderEventDetails.builder()
                    .errorCode(ErrorCode.GENERAL)
                    .message(e.getMessage())
                    .build());
            throw e;
        }
        emitProviderReady(ProviderEventDetails.builder().build());
    }

    abstract void connect(EvaluationContext ctx) throws Exception;
}
