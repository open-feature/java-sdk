import dev.openfeature.api.ErrorDetails;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import java.util.Map;

class PrintHook implements Hook<Object> {
    @Override
    public void after(HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
        System.out.println(ctx.flagKey() + " = " + details.value());
    }

    @Override
    public void error(HookContext<Object> ctx, ErrorDetails<Object> error, Map<String, Object> hints) {
        System.out.println(ctx.providerMetadata().name() + " failed: " + error.errorMessage());
    }
}
