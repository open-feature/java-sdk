package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FlagEvaluationOptionsTest {

    private final Hook<Boolean> first = new BooleanHook() {};
    private final Hook<String> second = new StringHook() {};

    @Test
    void carriesHooksAndHints() {
        FlagEvaluationOptions.Builder builder = FlagEvaluationOptions.builder()
                .hook(first)
                .hooks(List.of(second))
                .hookHints(Map.of("hint", 1));
        FlagEvaluationOptions options = builder.build();

        assertThat(options.hooks()).containsExactly(first, second);
        assertThat(options.hookHints()).containsExactly(Map.entry("hint", 1));
        assertThat(options)
                .isEqualTo(options)
                .isEqualTo(builder.build())
                .hasSameHashCodeAs(builder.build())
                .hasToString(builder.build().toString())
                .isNotEqualTo(FlagEvaluationOptions.EMPTY);
    }

    @Test
    void isImmutable() {
        Map<String, Object> hints = new HashMap<>();
        FlagEvaluationOptions options =
                FlagEvaluationOptions.builder().hookHints(hints).build();
        hints.put("hint", 1);

        assertThat(options.hookHints()).isEmpty();
        assertThatThrownBy(() -> options.hooks().add(first)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void treatsNullHintsAsNone() {
        assertThat(FlagEvaluationOptions.builder().hookHints(null).build()).isEqualTo(FlagEvaluationOptions.EMPTY);
    }
}
