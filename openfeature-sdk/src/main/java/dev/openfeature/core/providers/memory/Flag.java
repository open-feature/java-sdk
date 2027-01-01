package dev.openfeature.core.providers.memory;

import dev.openfeature.api.ImmutableMetadata;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * Flag representation for the in-memory provider.
 */
@ToString
@Builder
@Getter
@Accessors(fluent = true)
public class Flag<T> {
    @Singular
    private Map<String, Object> variants;

    private String defaultVariant;
    private ContextEvaluator<T> contextEvaluator;
    private ImmutableMetadata flagMetadata;
    private boolean disabled;
}
