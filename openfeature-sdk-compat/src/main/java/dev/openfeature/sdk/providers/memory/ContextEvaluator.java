package dev.openfeature.sdk.providers.memory;

import dev.openfeature.sdk.EvaluationContext;

/**
 * Context evaluator - use for resolving flag according to evaluation context, for handling targeting.
 *
 * @param <T> expected value type
 * @deprecated Use {@link dev.openfeature.core.providers.memory.ContextEvaluator}.
 */
@Deprecated
public interface ContextEvaluator<T> {

    T evaluate(Flag flag, EvaluationContext evaluationContext);
}
