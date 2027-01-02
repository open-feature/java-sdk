package dev.openfeature.sdk;

/**
 * Shows a transaction context propagator that was set through the 2.0 API to 1.x code.
 */
final class PropagatorV2ToV1 implements TransactionContextPropagator {
    private final dev.openfeature.api.TransactionContextPropagator propagator;

    private PropagatorV2ToV1(dev.openfeature.api.TransactionContextPropagator propagator) {
        this.propagator = propagator;
    }

    static TransactionContextPropagator of(dev.openfeature.api.TransactionContextPropagator propagator) {
        if (propagator instanceof PropagatorV1ToV2) {
            return ((PropagatorV1ToV2) propagator).original();
        }
        // what the engine starts with has a class of its own in 1.x
        return propagator instanceof dev.openfeature.core.NoOpTransactionContextPropagator
                ? new NoOpTransactionContextPropagator()
                : new PropagatorV2ToV1(propagator);
    }

    dev.openfeature.api.TransactionContextPropagator original() {
        return propagator;
    }

    @Override
    public EvaluationContext getTransactionContext() {
        return ContextV2ToV1.of(propagator.getTransactionContext());
    }

    @Override
    public void setTransactionContext(EvaluationContext evaluationContext) {
        propagator.setTransactionContext(ContextV1ToV2.of(evaluationContext));
    }
}
