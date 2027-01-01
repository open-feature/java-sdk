package dev.openfeature.sdk;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * A live view of a 1.x context for the 2.0 engine: later changes of a {@link MutableContext} stay visible, and only
 * the values that are read get converted.
 */
final class ContextV1ToV2 implements dev.openfeature.api.EvaluationContext {
    private final EvaluationContext context;

    private ContextV1ToV2(EvaluationContext context) {
        this.context = context;
    }

    static dev.openfeature.api.EvaluationContext of(EvaluationContext context) {
        if (context == null) {
            return null;
        }
        return context instanceof ContextV2ToV1 ? ((ContextV2ToV1) context).original() : new ContextV1ToV2(context);
    }

    EvaluationContext original() {
        return context;
    }

    @Override
    public String getTargetingKey() {
        return context.getTargetingKey();
    }

    @Override
    public dev.openfeature.api.EvaluationContext merge(dev.openfeature.api.EvaluationContext overridingContext) {
        return new dev.openfeature.api.ImmutableContext(getTargetingKey(), asMap()).merge(overridingContext);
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
    public dev.openfeature.api.Value getValue(String key) {
        return ToV2.of(context.getValue(key));
    }

    @Override
    public Map<String, dev.openfeature.api.Value> asMap() {
        return ToV2.values(context.asUnmodifiableMap());
    }

    @Override
    public Map<String, dev.openfeature.api.Value> asUnmodifiableMap() {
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
