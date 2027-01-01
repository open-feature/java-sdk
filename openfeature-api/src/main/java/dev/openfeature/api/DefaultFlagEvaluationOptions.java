package dev.openfeature.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class DefaultFlagEvaluationOptions implements FlagEvaluationOptions {
    private final List<Hook> hooks;
    private final Map<String, Object> hookHints;

    DefaultFlagEvaluationOptions(FlagEvaluationOptions.Builder builder) {
        this.hooks = Collections.unmodifiableList(new ArrayList<>(builder.hooks));
        this.hookHints = Collections.unmodifiableMap(new HashMap<>(builder.hookHints));
    }

    @Override
    public List<Hook> hooks() {
        return hooks;
    }

    @Override
    public Map<String, Object> hookHints() {
        return hookHints;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultFlagEvaluationOptions)) {
            return false;
        }
        DefaultFlagEvaluationOptions that = (DefaultFlagEvaluationOptions) o;
        return Objects.equals(hooks, that.hooks) && Objects.equals(hookHints, that.hookHints);
    }

    @Override
    public int hashCode() {
        return Objects.hash(hooks, hookHints);
    }

    @Override
    public String toString() {
        return "FlagEvaluationOptions{hooks=" + hooks + ", hookHints=" + hookHints + "}";
    }
}
