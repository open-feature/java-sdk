package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.core.fixtures.HookFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BooleanHookTest implements HookFixtures {

    private Hook<Boolean> hook;

    @BeforeEach
    void setupTest() {
        hook = mockBooleanHook();
    }

    @Test
    void verifyFlagValueTypeIsSupportedByHook() {
        boolean hookSupported = hook.supportsFlagValueType(FlagValueType.BOOLEAN);

        assertThat(hookSupported).isTrue();
    }

    @Test
    void verifyFlagValueTypeIsNotSupportedByHook() {
        boolean hookSupported = hook.supportsFlagValueType(FlagValueType.INTEGER);

        assertThat(hookSupported).isFalse();
    }
}
