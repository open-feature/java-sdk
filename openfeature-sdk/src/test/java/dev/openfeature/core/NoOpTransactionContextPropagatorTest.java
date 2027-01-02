package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.ImmutableContext;
import dev.openfeature.api.Value;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoOpTransactionContextPropagatorTest {

    NoOpTransactionContextPropagator contextPropagator = new NoOpTransactionContextPropagator();

    @Test
    public void emptyTransactionContext() {
        EvaluationContext result = contextPropagator.getTransactionContext();
        assertTrue(result.asMap().isEmpty());
    }

    @Test
    public void getTransactionContextReturnsEmptySingleton() {
        assertThat(contextPropagator.getTransactionContext()).isSameAs(ImmutableContext.EMPTY);
    }

    @Test
    public void setTransactionContext() {
        Map<String, Value> transactionAttrs = new HashMap<>();
        transactionAttrs.put("userId", new Value("userId"));
        EvaluationContext transactionCtx = new ImmutableContext(transactionAttrs);
        contextPropagator.setTransactionContext(transactionCtx);
        EvaluationContext result = contextPropagator.getTransactionContext();
        assertTrue(result.asMap().isEmpty());
    }
}
