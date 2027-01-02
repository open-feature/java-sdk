package dev.openfeature.core.testutils.testProvider;

import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FlagValueType;

public class FlagEvaluation {
    public final String flagKey;
    public final FlagValueType flagType;
    public final EvaluationContext evaluationContext;

    public FlagEvaluation(String flagKey, FlagValueType flagType, EvaluationContext evaluationContext) {
        this.flagKey = flagKey;
        this.flagType = flagType;
        this.evaluationContext = evaluationContext;
    }
}
