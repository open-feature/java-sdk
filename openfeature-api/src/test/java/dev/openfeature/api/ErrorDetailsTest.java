package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ErrorDetailsTest {

    private final FlagEvaluationDetails<String> details = FlagEvaluationDetails.<String>builder()
            .flagKey("flag")
            .value("default")
            .errorCode(ErrorCode.FLAG_NOT_FOUND)
            .errorMessage("no such flag")
            .build();

    @Test
    @DisplayName("should take code and message from the evaluation details")
    void withoutException() {
        ErrorDetails<String> error =
                ErrorDetails.<String>builder().details(details).build();

        assertThat(error.details()).isSameAs(details);
        assertThat(error.errorCode()).isEqualTo(ErrorCode.FLAG_NOT_FOUND);
        assertThat(error.errorMessage()).isEqualTo("no such flag");
        assertThat(error.exception()).isEmpty();
    }

    @Test
    @DisplayName("should carry the exception itself, and equal instances with the same values")
    void withException() {
        Exception exception = new IllegalStateException("broken");
        ErrorDetails.Builder<String> builder =
                ErrorDetails.<String>builder().details(details).exception(exception);
        ErrorDetails<String> error = builder.build();

        assertThat(error.exception()).containsSame(exception);
        assertThat(error)
                .isEqualTo(error)
                .isEqualTo(builder.build())
                .hasSameHashCodeAs(builder.build())
                .hasToString(builder.build().toString())
                .isNotEqualTo(builder.exception(null).build());
    }

    @Test
    @DisplayName("should require evaluation details with an error code")
    void requiresDetails() {
        assertThatThrownBy(() -> ErrorDetails.builder().build()).isInstanceOf(NullPointerException.class);

        var withoutError = ErrorDetails.builder()
                .details(FlagEvaluationDetails.builder().value("value").build());
        assertThatThrownBy(withoutError::build)
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("errorCode");
    }
}
