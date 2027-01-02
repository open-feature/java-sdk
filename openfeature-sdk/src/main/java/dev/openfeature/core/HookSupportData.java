package dev.openfeature.core;

import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/**
 * Encapsulates data for hook execution per flag evaluation.
 */
@Getter
class HookSupportData {

    List<Pair<Hook, HookContext>> hooks;
    LayeredEvaluationContext evaluationContext;
    Map<String, Object> hints;

    HookSupportData() {}
}
