package dev.openfeature.sdk;

import java.util.Map;
import java.util.Objects;
import lombok.experimental.Delegate;

// This context owns one immutable map of strings.
@SuppressWarnings({"checkstyle:MissingJavadocType", "checkstyle:MissingJavadocMethod"})
public final class StringStructureContext implements EvaluationContext {
    static final Object UNSAFE = new Object();

    private final String key;
    private final Object token = new Object();

    @Delegate
    private final EvaluationContext context;

    public StringStructureContext(String key, Map<String, String> strings) {
        this.key = Objects.requireNonNull(key);
        Map<String, Value> values = HashMapUtils.forEntries(strings.size());
        strings.forEach(
                (name, value) -> values.put(Objects.requireNonNull(name), new Value(Objects.requireNonNull(value))));
        this.context = new ImmutableContext(Map.of(key, new Value(new ImmutableStructure(values))));
    }

    public static Object tokenForObjectMap(EvaluationContext context, String key) {
        if (context instanceof StringStructureContext) {
            return inspectLayer(context, key, null);
        }
        if (context != null && context.getClass() == LayeredEvaluationContext.class) {
            return ((LayeredEvaluationContext) context).certifiedObjectMapToken(key);
        }
        return null;
    }

    static Object inspectLayer(EvaluationContext layer, String key, Object previous) {
        if (previous == UNSAFE || layer == null) {
            return previous;
        }
        if (layer instanceof StringStructureContext) {
            StringStructureContext own = (StringStructureContext) layer;
            return own.key.equals(key) ? own.token : previous;
        }
        if (layer instanceof ImmutableContext && ((ImmutableContext) layer).isStringProjectionSafe()) {
            return ((ImmutableContext) layer).containsProjectionKey(key) ? null : previous;
        }
        if (layer.getClass() == MutableContext.class) {
            return ((MutableContext) layer).inspectProjectionKey(key, previous);
        }
        return UNSAFE;
    }

    static boolean areSafeAttributes(Map<String, Value> attributes) {
        for (var entry : attributes.entrySet()) {
            if (entry.getKey() == null || !isSafeValue(entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    static boolean isSafeValue(Value value) {
        return value != null
                && value.getClass() == Value.class
                && (value.isString()
                        || (value.asStructure() instanceof ImmutableStructure
                                && ((ImmutableStructure) value.asStructure()).containsOnlyStrings()));
    }

    @Override
    public boolean equals(Object other) {
        return context.equals(other);
    }

    @Override
    public int hashCode() {
        return context.hashCode();
    }
}
