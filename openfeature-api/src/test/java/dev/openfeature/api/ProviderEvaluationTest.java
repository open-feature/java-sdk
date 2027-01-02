package dev.openfeature.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProviderEvaluationTest {

    @Test
    @DisplayName("should build without any value, and have empty metadata then")
    public void empty() {
        ProviderEvaluation<Integer> details =
                ProviderEvaluation.<Integer>builder().build();
        assertNull(details.value());
        assertSame(ImmutableMetadata.EMPTY, details.flagMetadata());
        assertSame(
                ImmutableMetadata.EMPTY,
                ProviderEvaluation.<Integer>builder().flagMetadata(null).build().flagMetadata());
    }

    @Test
    @DisplayName("should carry every value")
    public void carriesEveryValue() {

        Integer value = 100;
        String variant = "1-hundred";
        Reason reason = Reason.DEFAULT;
        ErrorCode errorCode = ErrorCode.GENERAL;
        String errorMessage = "message";
        ImmutableMetadata metadata = ImmutableMetadata.builder().build();

        ProviderEvaluation<Integer> details = ProviderEvaluation.<Integer>builder()
                .value(value)
                .variant(variant)
                .reason(reason.toString())
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .flagMetadata(metadata)
                .build();

        assertEquals(value, details.value());
        assertEquals(variant, details.variant());
        assertEquals(reason.toString(), details.reason());
        assertEquals(errorCode, details.errorCode());
        assertEquals(errorMessage, details.errorMessage());
        assertEquals(metadata, details.flagMetadata());
    }

    @Test
    @DisplayName("should be equal to an instance with the same values only")
    void equality() {
        ProviderEvaluation.Builder<String> builder =
                ProviderEvaluation.<String>builder().value("value").variant("variant");
        ProviderEvaluation<String> details = builder.build();

        assertEquals(details, details);
        assertEquals(details, builder.build());
        assertEquals(details.hashCode(), builder.build().hashCode());
        assertEquals(details.toString(), builder.build().toString());
        assertNotEquals(details, builder.reason(Reason.STATIC.toString()).build());
        assertNotEquals(details, mock(ProviderEvaluation.class));
    }

    @Test
    @DisplayName("should copy every value into a new builder")
    void toBuilder() {
        ProviderEvaluation<String> details = ProviderEvaluation.<String>builder()
                .value("value")
                .variant("variant")
                .reason(Reason.STATIC.toString())
                .errorCode(ErrorCode.GENERAL)
                .errorMessage("message")
                .flagMetadata(
                        ImmutableMetadata.builder().addString("key", "value").build())
                .build();

        assertEquals(details, details.toBuilder().build());
        assertEquals("other", details.toBuilder().value("other").build().value());
        assertEquals("value", details.value());
    }
}
