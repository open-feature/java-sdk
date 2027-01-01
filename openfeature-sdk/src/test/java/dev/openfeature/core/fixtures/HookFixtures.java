package dev.openfeature.core.fixtures;

import static org.mockito.Mockito.spy;

import dev.openfeature.api.BooleanHook;
import dev.openfeature.api.DoubleHook;
import dev.openfeature.api.Hook;
import dev.openfeature.api.IntegerHook;
import dev.openfeature.api.LongHook;
import dev.openfeature.api.ObjectHook;
import dev.openfeature.api.StringHook;

public interface HookFixtures {

    default Hook<Boolean> mockBooleanHook() {
        return spy(BooleanHook.class);
    }

    default Hook<String> mockStringHook() {
        return spy(StringHook.class);
    }

    default Hook<Integer> mockIntegerHook() {
        return spy(IntegerHook.class);
    }

    default Hook<Long> mockLongHook() {
        return spy(LongHook.class);
    }

    default Hook<Double> mockDoubleHook() {
        return spy(DoubleHook.class);
    }

    default Hook<Object> mockObjectHook() {
        return spy(ObjectHook.class);
    }

    default Hook<?> mockGenericHook() {
        return spy(Hook.class);
    }
}
