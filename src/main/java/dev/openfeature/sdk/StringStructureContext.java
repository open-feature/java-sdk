package dev.openfeature.sdk;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import lombok.experimental.Delegate;

// This context owns one immutable map of strings.
@SuppressWarnings({"checkstyle:MissingJavadocType", "checkstyle:MissingJavadocMethod"})
public final class StringStructureContext implements EvaluationContext {
    static final Object UNSAFE = new Object();

    private final String key;
    private final Map<String, String> strings;
    private final Value token;

    @Delegate(excludes = ObjectMapView.class)
    private final EvaluationContext context;

    public StringStructureContext(String key, Map<String, String> strings) {
        this.key = Objects.requireNonNull(key);
        this.strings = Map.copyOf(strings);
        Map<String, Value> values = new HashMap<>();
        this.strings.forEach((name, value) -> values.put(name, new Value(value)));
        this.token = new Value(new ImmutableStructure(values));
        this.context = new ImmutableContext(Map.of(key, token));
    }

    public static Object tokenForObjectMap(EvaluationContext context, String key) {
        if (context instanceof StringStructureContext) {
            StringStructureContext own = (StringStructureContext) context;
            return own.key.equals(key) ? own.token : null;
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
    public Map<String, Object> asObjectMap() {
        Map<String, Object> result = new HashMap<>();
        result.put(key, new HashMap<>(strings));
        return result;
    }

    @Override
    public boolean equals(Object other) {
        return context.equals(other);
    }

    @Override
    public int hashCode() {
        return context.hashCode();
    }

    private interface ObjectMapView {
        Map<String, Object> asObjectMap();
    }
}
