package dev.openfeature.api;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents an evaluation event.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 */
public interface EvaluationEvent {

    /**
     * The name of the event.
     */
    String name();

    /**
     * The attributes of the event.
     *
     * @return an unmodifiable map, values may be {@code null}
     */
    Map<String, Object> attributes();

    /**
     * Creates a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link EvaluationEvent}.
     */
    final class Builder {
        String name;
        final Map<String, Object> attributes = new HashMap<>();

        private Builder() {}

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder attribute(String key, Object value) {
            attributes.put(key, value);
            return this;
        }

        public Builder attributes(Map<String, Object> attributes) {
            this.attributes.putAll(attributes);
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link EvaluationEvent}
         */
        public EvaluationEvent build() {
            return new DefaultEvaluationEvent(this);
        }
    }
}
