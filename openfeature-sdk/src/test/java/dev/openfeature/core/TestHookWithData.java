package dev.openfeature.core;

import dev.openfeature.api.ErrorDetails;
import dev.openfeature.api.EvaluationContext;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.Hook;
import dev.openfeature.api.HookContext;
import dev.openfeature.api.HookData;
import java.util.Map;
import java.util.Optional;

class TestHookWithData implements Hook {
    private final Object value;
    HookData hookData = null;

    public TestHookWithData(Object value) {
        this.value = value;
    }

    public TestHookWithData() {
        this("test");
    }

    @Override
    public Optional<EvaluationContext> before(HookContext ctx, Map hints) {
        ctx.hookData().set("before", value);
        hookData = ctx.hookData();
        return Optional.empty();
    }

    @Override
    public void after(HookContext ctx, FlagEvaluationDetails details, Map hints) {
        ctx.hookData().set("after", value);
        hookData = ctx.hookData();
    }

    @Override
    public void error(HookContext ctx, ErrorDetails error, Map hints) {
        ctx.hookData().set("error", value);
        hookData = ctx.hookData();
    }

    @Override
    public void finallyAfter(HookContext ctx, FlagEvaluationDetails details, Map hints) {
        ctx.hookData().set("finallyAfter", value);
        hookData = ctx.hookData();
    }
}
