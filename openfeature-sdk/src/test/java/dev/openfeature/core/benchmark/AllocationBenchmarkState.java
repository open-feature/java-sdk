package dev.openfeature.core.benchmark;

import dev.openfeature.api.Client;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.ImmutableContext;
import dev.openfeature.api.StringHook;
import dev.openfeature.api.Value;
import dev.openfeature.core.NoOpProvider;
import dev.openfeature.core.OpenFeatureAPI;
import dev.openfeature.core.ThreadLocalTransactionContextPropagator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;

@State(Scope.Benchmark)
public class AllocationBenchmarkState {
    public final Client client;
    public final Map<String, Value> transactionAttr;
    public final Map<String, Value> transactionAttr2;
    public final EvaluationContext invocationContext;

    public AllocationBenchmarkState() {
        long start = System.currentTimeMillis();
        OpenFeatureAPI.getInstance().setProviderAndWait(new NoOpProvider());
        OpenFeatureAPI.getInstance().setTransactionContextPropagator(new ThreadLocalTransactionContextPropagator());
        long end = System.currentTimeMillis();
        System.out.println("Setup time: " + (end - start) + "ms");
        Map<String, Value> globalAttrs = new HashMap<>();
        globalAttrs.put("global", new Value(1));
        EvaluationContext globalContext = new ImmutableContext(globalAttrs);
        OpenFeatureAPI.getInstance().setEvaluationContext(globalContext);

        client = OpenFeatureAPI.getInstance().getClient();

        Map<String, Value> clientAttrs = new HashMap<>();
        clientAttrs.put("client", new Value(2));
        client.setEvaluationContext(new ImmutableContext(clientAttrs));

        transactionAttr = new HashMap<>();
        transactionAttr.put("trans", new Value(4));

        transactionAttr2 = new HashMap<>();
        transactionAttr2.put("trans2", new Value(5));

        Map<String, Value> invocationAttrs = new HashMap<>();
        invocationAttrs.put("invoke", new Value(3));
        invocationContext = new ImmutableContext(invocationAttrs);

        Map<String, Value> hookAttrs = new HashMap<>();
        hookAttrs.put("hook", new Value(30));
        Optional<EvaluationContext> hookCtx = Optional.of(new ImmutableContext(hookAttrs));

        client.addHooks(new StringHook() {
            @Override
            public Optional<EvaluationContext> before(HookContext<String> ctx, Map<String, Object> hints) {
                return hookCtx;
            }
        });
    }
}
