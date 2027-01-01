package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EvaluationEventTest {

    @Test
    void carriesNameAndAttributes() {
        EvaluationEvent.Builder builder = EvaluationEvent.builder()
                .name("event")
                .attribute("a", 1)
                .attribute("missing", null)
                .attributes(Map.of("b", 2));
        EvaluationEvent event = builder.build();

        assertThat(event.name()).isEqualTo("event");
        assertThat(event.attributes())
                .containsEntry("a", 1)
                .containsEntry("b", 2)
                .containsEntry("missing", null);
        assertThat(event)
                .isEqualTo(event)
                .isEqualTo(builder.build())
                .hasSameHashCodeAs(builder.build())
                .hasToString(builder.build().toString())
                .isNotEqualTo(builder.name("other").build());
    }

    @Test
    void isImmutable() {
        EvaluationEvent.Builder builder = EvaluationEvent.builder();
        EvaluationEvent event = builder.build();
        builder.attribute("a", 1);

        assertThat(event.attributes()).isEmpty();
        assertThatThrownBy(() -> event.attributes().put("a", 1)).isInstanceOf(UnsupportedOperationException.class);
    }
}
