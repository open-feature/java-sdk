package dev.openfeature.api;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Options of a single evaluation.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 */
public interface FlagEvaluationOptions {

    FlagEvaluationOptions EMPTY = builder().build();

    /**
     * The hooks to run for this evaluation only.
     */
    List<Hook> hooks();

    /**
     * Data for the hooks of this evaluation.
     */
    Map<String, Object> hookHints();

    /**
     * Creates a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link FlagEvaluationOptions}.
     */
    final class Builder {
        final List<Hook> hooks = new ArrayList<>();
        Map<String, Object> hookHints = Collections.emptyMap();

        private Builder() {}

        public Builder hook(Hook hook) {
            hooks.add(hook);
            return this;
        }

        public Builder hooks(Collection<? extends Hook> hooks) {
            this.hooks.addAll(hooks);
            return this;
        }

        /**
         * Sets the hints, {@code null} means none.
         */
        public Builder hookHints(Map<String, Object> hookHints) {
            this.hookHints = hookHints == null ? Collections.emptyMap() : hookHints;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link FlagEvaluationOptions}
         */
        public FlagEvaluationOptions build() {
            return new DefaultFlagEvaluationOptions(this);
        }
    }
}
