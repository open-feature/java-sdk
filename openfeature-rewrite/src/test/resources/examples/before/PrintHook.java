import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.HookContext;
import java.util.Map;

class PrintHook implements Hook<Object> {
    @Override
    public void after(HookContext<Object> ctx, FlagEvaluationDetails<Object> details, Map<String, Object> hints) {
        System.out.println(ctx.getFlagKey() + " = " + details.getValue());
    }

    @Override
    public void error(HookContext<Object> ctx, Exception error, Map<String, Object> hints) {
        System.out.println(ctx.getProviderMetadata().getName() + " failed: " + error.getMessage());
    }
}
