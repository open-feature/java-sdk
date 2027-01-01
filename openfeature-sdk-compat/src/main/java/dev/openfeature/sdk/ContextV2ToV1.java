package dev.openfeature.sdk;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * A live view of a 2.0 context for 1.x code. Hooks keep one for a whole evaluation and see what other hooks add, and
 * only the values that are read get converted.
 *
 * <p>It is a {@link LayeredEvaluationContext} without layers, the type 1.x passes to providers and hooks.
 */
final class ContextV2ToV1 extends LayeredEvaluationContext {
    private final dev.openfeature.api.EvaluationContext context;

    private ContextV2ToV1(dev.openfeature.api.EvaluationContext context) {
        super(null, null, null, null);
        this.context = context;
    }

    static EvaluationContext of(dev.openfeature.api.EvaluationContext context) {
        if (context == null) {
            return null;
        }
        if (context instanceof ContextV1ToV2) {
            return ((ContextV1ToV2) context).original();
        }
        return context instanceof dev.openfeature.api.ImmutableContext
                ? new ImmutableContext(context.getTargetingKey(), ToV1.values(context.asUnmodifiableMap()))
                : new ContextV2ToV1(context);
    }

    dev.openfeature.api.EvaluationContext original() {
        return context;
    }

    @Override
    public String getTargetingKey() {
        return context.getTargetingKey();
    }

    @Override
    public EvaluationContext merge(EvaluationContext overridingContext) {
        return new ImmutableContext(getTargetingKey(), asMap()).merge(overridingContext);
    }

    @Override
    public boolean isEmpty() {
        return context.isEmpty();
    }

    @Override
    public Set<String> keySet() {
        return context.keySet();
    }

    @Override
    public Value getValue(String key) {
        return ToV1.of(context.getValue(key));
    }

    @Override
    public Map<String, Value> asMap() {
        return ToV1.values(context.asUnmodifiableMap());
    }

    @Override
    public Map<String, Value> asUnmodifiableMap() {
        return Collections.unmodifiableMap(asMap());
    }

    @Override
    public Map<String, Object> asObjectMap() {
        return context.asObjectMap();
    }

    @Override
    public boolean equals(Object o) {
        return isEqualTo(o);
    }

    @Override
    public int hashCode() {
        return asMap().hashCode();
    }

    @Override
    public String toString() {
        return context.toString();
    }
}
