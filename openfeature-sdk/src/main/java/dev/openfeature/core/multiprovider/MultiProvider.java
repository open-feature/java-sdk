package dev.openfeature.core.multiprovider;

import dev.openfeature.api.ClientMetadata;
import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.EventProvider;
import dev.openfeature.api.FeatureProvider;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.FlagValueType;
import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.Metadata;
import dev.openfeature.api.ProviderEvaluation;
import dev.openfeature.api.ProviderEventDetails;
import dev.openfeature.api.Value;
import dev.openfeature.api.exceptions.OpenFeatureError;
import dev.openfeature.core.MultiProviderHookExecutor;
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
 */
@Slf4j
public class MultiProvider extends EventProvider {

    @Getter
    private static final String NAME = "multiprovider";

    // Use CPU count as upper bound for init threads.
    public static final int INIT_THREADS_COUNT = Runtime.getRuntime().availableProcessors();

    private final List<FeatureProvider> providers;
    private final Strategy strategy;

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
        this.providers = Collections.unmodifiableList(new ArrayList<>(providers));
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private final List<Hook> providerHooks = List.of(new Hook() {
        @Override
        public Optional before(HookContext ctx, Map hints) {
            localHookExecutionContext.set(new HookExecutionContext(ctx.clientMetadata(), snapshotHints(hints)));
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
     * @throws Exception on error (e.g. wrapped {@link ExecutionException}
     *                   from a failing provider)
     */
    @Override
    public void initialize(EvaluationContext evaluationContext) throws Exception {
        initialize(evaluationContext, null);
    }

    /**
     * {@inheritDoc}
     *
     * @throws Exception on error (e.g. wrapped {@link ExecutionException}
     *                   from a failing provider)
     */
    @Override
    public void initialize(EvaluationContext evaluationContext, String domain) throws Exception {
        var metadataBuilder = MultiProviderMetadata.builder().name(NAME);

        if (providers.isEmpty()) {
            metadataBuilder.originalMetadata(Collections.emptyList());
            metadata = metadataBuilder.build();
            emitProviderReady(ProviderEventDetails.builder().build());
            return;
        }

        List<Metadata> providersMetadata = new ArrayList<>(providers.size());

        var executorService = Executors.newFixedThreadPool(Math.min(INIT_THREADS_COUNT, providers.size()));
        try {
            Collection<Callable<Void>> tasks = new ArrayList<>(providers.size());
            for (FeatureProvider provider : providers) {
                if (provider instanceof EventProvider) {
                    tasks.add(() -> {
                        ((EventProvider) provider).initialize(evaluationContext, domain);
                        return null;
                    });
                }
                providersMetadata.add(provider.getMetadata());
            }

            metadataBuilder.originalMetadata(Collections.unmodifiableList(providersMetadata));

            List<Future<Void>> results = executorService.invokeAll(tasks);
            for (Future<Void> result : results) {
                // re-throws any provider initialize exception, wrapped in an ExecutionException
                result.get();
            }
        } catch (Exception e) {
            // on any provider init failure, shut down via the standard path to avoid a limbo state
            try {
                shutdown();
            } catch (Exception shutdownEx) {
                log.error("error during shutdown after failed initialize", shutdownEx);
            }
            emitProviderError(ProviderEventDetails.builder()
                    .message(e.getMessage())
                    .errorCode(errorCodeOf(e))
                    .build());
            throw e;
        } finally {
            executorService.shutdown();
        }

        metadata = metadataBuilder.build();
        emitProviderReady(ProviderEventDetails.builder().build());
    }

    // a child that failed for good makes the multi-provider fail for good, all children are shut down by now
    private static ErrorCode errorCodeOf(Exception failure) {
        Throwable cause = failure instanceof ExecutionException ? failure.getCause() : failure;
        ErrorCode errorCode = cause instanceof OpenFeatureError ? ((OpenFeatureError) cause).getErrorCode() : null;
        return errorCode == null ? ErrorCode.GENERAL : errorCode;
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
        for (FeatureProvider provider : providers) {
            try {
                provider.shutdown();
            } catch (Exception e) {
                log.error("error shutdown provider {}", provider.getMetadata().name(), e);
            }
        }
        log.debug("shutdown end");
        // Important: ensure EventProvider's executor is also shut down
        super.shutdown();
    }
}
