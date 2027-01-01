package dev.openfeature.sdk.providers.memory;

import dev.openfeature.sdk.ImmutableMetadata;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;
import lombok.ToString;

/**
 * Flag representation for the in-memory provider.
 *
 * @deprecated Use {@link dev.openfeature.core.providers.memory.Flag}.
 */
@Deprecated
@ToString
@Builder
@Getter
public class Flag<T> {
    @Singular
    private Map<String, Object> variants;

    private String defaultVariant;
    private ContextEvaluator<T> contextEvaluator;
    private ImmutableMetadata flagMetadata;
    private boolean disabled;
}
