package dev.openfeature.sdk;

/**
 * Lets the 2.0 engine use a 1.x transaction context propagator.
 */
final class PropagatorV1ToV2 implements dev.openfeature.api.TransactionContextPropagator {
    private final TransactionContextPropagator propagator;

    private PropagatorV1ToV2(TransactionContextPropagator propagator) {
        this.propagator = propagator;
    }

    static dev.openfeature.api.TransactionContextPropagator of(TransactionContextPropagator propagator) {
        if (propagator == null) {
            return null;
        }
        return propagator instanceof PropagatorV2ToV1
                ? ((PropagatorV2ToV1) propagator).original()
                : new PropagatorV1ToV2(propagator);
    }

    TransactionContextPropagator original() {
        return propagator;
    }

    @Override
    public dev.openfeature.api.EvaluationContext getTransactionContext() {
        return ContextV1ToV2.of(propagator.getTransactionContext());
    }

    @Override
    public void setTransactionContext(dev.openfeature.api.EvaluationContext evaluationContext) {
        propagator.setTransactionContext(ContextV2ToV1.of(evaluationContext));
    }
}
