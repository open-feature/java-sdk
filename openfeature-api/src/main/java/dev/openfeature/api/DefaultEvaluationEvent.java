package dev.openfeature.api;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class DefaultEvaluationEvent implements EvaluationEvent {
    private final String name;
    private final Map<String, Object> attributes;

    DefaultEvaluationEvent(EvaluationEvent.Builder builder) {
        this.name = builder.name;
        this.attributes = Collections.unmodifiableMap(new HashMap<>(builder.attributes));
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Map<String, Object> attributes() {
        return attributes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultEvaluationEvent)) {
            return false;
        }
        DefaultEvaluationEvent that = (DefaultEvaluationEvent) o;
        return Objects.equals(name, that.name) && Objects.equals(attributes, that.attributes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, attributes);
    }

    @Override
    public String toString() {
        return "EvaluationEvent{name=" + name + ", attributes=" + attributes + "}";
    }
}
