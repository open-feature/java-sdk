package dev.openfeature.sdk.multiprovider;

import dev.openfeature.sdk.ClientMetadata;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.EventProvider;
import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.FlagValueType;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.HookContext;
import dev.openfeature.sdk.Metadata;
import dev.openfeature.sdk.MultiProviderHookExecutor;
import dev.openfeature.sdk.ProviderEvaluation;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.exceptions.GeneralError;
import dev.openfeature.sdk.internal.ConfigurableThreadFactory;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BiFunction;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * <b>Experimental:</b> Provider implementation for multi-provider.
 *
 * <p>This provider delegates flag evaluations to multiple underlying providers using a configurable
 * {@link Strategy}. It also exposes combined metadata containing the original metadata of each
 * underlying provider.
 *
 * <p>Hooks registered on the child providers are executed around each child evaluation, so a child
 * provider's own hooks observe the evaluation it takes part in.
 *
 * <p>Child lifecycle events are aggregated using worst-status precedence. A failed initialization
 * does not shut down the children: a child can recover by emitting a ready event later.
 * Aggregate events are delivered asynchronously in tracker transition order.
 */
@Slf4j
public class MultiProvider extends EventProvider {

    @Getter
    private static final String NAME = "multiprovider";

    // Use CPU count as upper bound for init threads.
    public static final int INIT_THREADS_COUNT = Runtime.getRuntime().availableProcessors();

    private final List<FeatureProvider> providers;
    private final Strategy strategy;
    private final MultiProviderStatusTracker statusTracker =
            new MultiProviderStatusTracker(this::emit, this::emitInitializationEvent);

    // side-channel for hook-context not passed to resolvers; assumes before/resolve share a thread
    private final ThreadLocal<HookExecutionContext> localHookExecutionContext = new ThreadLocal<>();
    private final ClientMetadata hookClientMetadata = MultiProvider::getNAME;
    private final MultiProviderHookExecutor hookExecutor = new MultiProviderHookExecutor();

    private MultiProviderMetadata metadata;

    /**
     * Constructs a MultiProvider with the given list of FeatureProviders, by default uses
     * {@link FirstMatchStrategy}.
     *
     * @param providers the list of FeatureProviders to initialize the MultiProvider with
     */
    public MultiProvider(List<FeatureProvider> providers) {
        this(providers, new FirstMatchStrategy());
    }

    /**
     * Constructs a MultiProvider with the given list of FeatureProviders and a strategy.
     *
     * @param providers the list of FeatureProviders to initialize the MultiProvider with
     * @param strategy  the strategy (if {@code null}, {@link FirstMatchStrategy} is used)
     */
    public MultiProvider(List<FeatureProvider> providers, Strategy strategy) {
        // Queue whole deliveries so tracker transition order is preserved through the SDK state update.
        super(Executors.newSingleThreadExecutor(
                new ConfigurableThreadFactory("openfeature-multiprovider-event-emitter-thread", true)));
        this.providers = Collections.unmodifiableList(new ArrayList<>(providers));
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private final List<Hook> providerHooks = List.of(new Hook() {
        @Override
        public Optional before(HookContext ctx, Map hints) {
            localHookExecutionContext.set(new HookExecutionContext(ctx.getClientMetadata(), snapshotHints(hints)));
            return Optional.empty();
        }

        @Override
        public void finallyAfter(HookContext ctx, FlagEvaluationDetails details, Map hints) {
            localHookExecutionContext.remove();
        }
    });

    /**
     * Provider-level hooks for this MultiProvider. Includes a {@code before} hook that captures the
     * {@link ClientMetadata} and hints from the SDK lifecycle for use during per-child hook execution.
     */
    @Override
    public List<Hook> getProviderHooks() {
        return providerHooks;
    }

    // defensive copy: mutable hookHints may be read by parallel strategies; plain copy allows nulls
    private static Map<String, Object> snapshotHints(Map<String, Object> hints) {
        if (hints == null || hints.isEmpty()) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(new HashMap<>(hints));
    }

    /**
     * {@inheritDoc}
     *
     * @throws Exception on error (e.g. wrapped {@link java.util.concurrent.ExecutionException}
     *                   from a failing provider)
     */
    @Override
    public void initialize(EvaluationContext evaluationContext) throws Exception {
        initialize(evaluationContext, null);
    }

    /**
     * {@inheritDoc}
     *
     * @throws Exception on error (e.g. wrapped {@link java.util.concurrent.ExecutionException}
     *                   from a failing provider)
     */
    @Override
    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        var metadataBuilder = MultiProviderMetadata.builder().name(NAME);

        if (providers.isEmpty()) {
            metadataBuilder.originalMetadata(Collections.emptyList());
            metadata = metadataBuilder.build();
            return;
        }

        List<Metadata> providersMetadata = new ArrayList<>(providers.size());

        statusTracker.attach(providers);
        var executorService = Executors.newFixedThreadPool(Math.min(INIT_THREADS_COUNT, providers.size()));
        try {
            Collection<Callable<Void>> tasks = new ArrayList<>(providers.size());
            for (FeatureProvider provider : providers) {
                tasks.add(() -> {
                    statusTracker.initialize(provider, evaluationContext, domain);
                    return null;
                });
                providersMetadata.add(provider.getMetadata());
            }

            metadataBuilder.originalMetadata(Collections.unmodifiableList(providersMetadata));

            metadata = metadataBuilder.build();
            List<Future<Void>> results = executorService.invokeAll(tasks);
            ExecutionException failure = null;
            for (Future<Void> result : results) {
                try {
                    result.get();
                } catch (ExecutionException error) {
                    if (error.getCause() instanceof Error) {
                        throw error;
                    }
                    if (failure == null) {
                        failure = error;
                    }
                }
            }
            ProviderState state = statusTracker.initialized();
            if (state == ProviderState.FATAL) {
                throw new FatalError("A child provider failed initialization fatally", failure);
            }
            // A failed child may have recovered while another child was still initializing.
            // Report the current aggregate state instead of reviving that historical error.
            if (failure != null && state == ProviderState.ERROR) {
                throw failure;
            }
            if (state == ProviderState.ERROR) {
                throw new GeneralError("A child provider emitted an error during initialization");
            }
        } finally {
            executorService.shutdown();
        }
    }

    @SuppressFBWarnings(value = "EI_EXPOSE_REP")
    @Override
    public Metadata getMetadata() {
        return metadata;
    }

    @Override
    public ProviderEvaluation<Boolean> getBooleanEvaluation(String key, Boolean defaultValue, EvaluationContext ctx) {
        HookExecutionContext hookCtx = currentHookExecutionContext();
        return strategy.evaluate(
                providers,
                key,
                defaultValue,
                ctx,
                provider -> evaluateChild(
                        hookCtx,
                        provider,
                        key,
                        defaultValue,
                        ctx,
                        FlagValueType.BOOLEAN,
                        (p, evaluationContext) -> p.getBooleanEvaluation(key, defaultValue, evaluationContext)));
    }

    @Override
    public ProviderEvaluation<String> getStringEvaluation(String key, String defaultValue, EvaluationContext ctx) {
        HookExecutionContext hookCtx = currentHookExecutionContext();
        return strategy.evaluate(
                providers,
                key,
                defaultValue,
                ctx,
                provider -> evaluateChild(
                        hookCtx,
                        provider,
                        key,
                        defaultValue,
                        ctx,
                        FlagValueType.STRING,
                        (p, evaluationContext) -> p.getStringEvaluation(key, defaultValue, evaluationContext)));
    }

    @Override
    public ProviderEvaluation<Integer> getIntegerEvaluation(String key, Integer defaultValue, EvaluationContext ctx) {
        HookExecutionContext hookCtx = currentHookExecutionContext();
        return strategy.evaluate(
                providers,
                key,
                defaultValue,
                ctx,
                provider -> evaluateChild(
                        hookCtx,
                        provider,
                        key,
                        defaultValue,
                        ctx,
                        FlagValueType.INTEGER,
                        (p, evaluationContext) -> p.getIntegerEvaluation(key, defaultValue, evaluationContext)));
    }

    @Override
    public ProviderEvaluation<Double> getDoubleEvaluation(String key, Double defaultValue, EvaluationContext ctx) {
        HookExecutionContext hookCtx = currentHookExecutionContext();
        return strategy.evaluate(
                providers,
                key,
                defaultValue,
                ctx,
                provider -> evaluateChild(
                        hookCtx,
                        provider,
                        key,
                        defaultValue,
                        ctx,
                        FlagValueType.DOUBLE,
                        (p, evaluationContext) -> p.getDoubleEvaluation(key, defaultValue, evaluationContext)));
    }

    @Override
    public ProviderEvaluation<Value> getObjectEvaluation(String key, Value defaultValue, EvaluationContext ctx) {
        HookExecutionContext hookCtx = currentHookExecutionContext();
        return strategy.evaluate(
                providers,
                key,
                defaultValue,
                ctx,
                provider -> evaluateChild(
                        hookCtx,
                        provider,
                        key,
                        defaultValue,
                        ctx,
                        FlagValueType.OBJECT,
                        (p, evaluationContext) -> p.getObjectEvaluation(key, defaultValue, evaluationContext)));
    }

    // runs the child's own hooks; caller-thread snapshot
    private <T> ProviderEvaluation<T> evaluateChild(
            HookExecutionContext hookExecutionContext,
            FeatureProvider provider,
            String key,
            T defaultValue,
            EvaluationContext ctx,
            FlagValueType type,
            BiFunction<FeatureProvider, EvaluationContext, ProviderEvaluation<T>> providerFunction) {
        ClientMetadata clientMetadata =
                hookExecutionContext != null ? hookExecutionContext.clientMetadata : hookClientMetadata;
        Map<String, Object> hints = hookExecutionContext != null ? hookExecutionContext.hints : Collections.emptyMap();
        return hookExecutor.execute(provider, key, defaultValue, type, ctx, clientMetadata, hints, providerFunction);
    }

    private HookExecutionContext currentHookExecutionContext() {
        return localHookExecutionContext.get();
    }

    @Override
    public void shutdown() {
        log.debug("shutdown begin");
        statusTracker.detach();
        for (FeatureProvider provider : providers) {
            try {
                provider.shutdown();
            } catch (Exception e) {
                log.error("error shutdown provider {}", provider.getMetadata().getName(), e);
            }
        }
        log.debug("shutdown end");
        // Important: ensure EventProvider's executor is also shut down
        super.shutdown();
    }
}
