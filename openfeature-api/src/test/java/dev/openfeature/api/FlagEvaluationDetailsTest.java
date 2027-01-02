package dev.openfeature.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FlagEvaluationDetailsTest {

    @Test
    @DisplayName("should build without any value, and have empty metadata then")
    public void empty() {
        FlagEvaluationDetails<Integer> details =
                FlagEvaluationDetails.<Integer>builder().build();
        assertNull(details.value());
        assertSame(ImmutableMetadata.EMPTY, details.flagMetadata());
        assertSame(
                ImmutableMetadata.EMPTY,
                FlagEvaluationDetails.<Integer>builder()
                        .flagMetadata(null)
                        .build()
                        .flagMetadata());
    }

    @Test
    @DisplayName("should carry every value")
    public void carriesEveryValue() {

        String flagKey = "my-flag";
        Integer value = 100;
        String variant = "1-hundred";
        Reason reason = Reason.DEFAULT;
        ErrorCode errorCode = ErrorCode.GENERAL;
        String errorMessage = "message";
        ImmutableMetadata metadata = ImmutableMetadata.builder().build();

        FlagEvaluationDetails<Integer> details = FlagEvaluationDetails.<Integer>builder()
                .flagKey(flagKey)
                .value(value)
                .variant(variant)
                .reason(reason.toString())
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .flagMetadata(metadata)
                .build();

        assertEquals(flagKey, details.flagKey());
        assertEquals(value, details.value());
        assertEquals(variant, details.variant());
        assertEquals(reason.toString(), details.reason());
        assertEquals(errorCode, details.errorCode());
        assertEquals(errorMessage, details.errorMessage());
        assertEquals(metadata, details.flagMetadata());
    }

    @Test
    @DisplayName("should be able to compare 2 FlagEvaluationDetails")
    public void compareFlagEvaluationDetails() {
        FlagEvaluationDetails fed1 = FlagEvaluationDetails.builder()
                .reason(Reason.ERROR.toString())
                .value(false)
                .errorCode(ErrorCode.GENERAL)
                .errorMessage("error XXX")
                .flagMetadata(
                        ImmutableMetadata.builder().addString("metadata", "1").build())
                .build();

        FlagEvaluationDetails fed2 = FlagEvaluationDetails.builder()
                .reason(Reason.ERROR.toString())
                .value(false)
                .errorCode(ErrorCode.GENERAL)
                .errorMessage("error XXX")
                .flagMetadata(
                        ImmutableMetadata.builder().addString("metadata", "1").build())
                .build();

        assertEquals(fed1, fed2);
    }

    @Test
    @DisplayName("should be equal to an instance with the same values only")
    void equality() {
        FlagEvaluationDetails.Builder<String> builder =
                FlagEvaluationDetails.<String>builder().value("value").variant("variant");
        FlagEvaluationDetails<String> details = builder.build();

        assertEquals(details, details);
        assertEquals(details, builder.build());
        assertEquals(details.hashCode(), builder.build().hashCode());
        assertEquals(details.toString(), builder.build().toString());
        assertNotEquals(details, builder.reason(Reason.STATIC.toString()).build());
        assertNotEquals(details, mock(FlagEvaluationDetails.class));
    }

    @Test
    @DisplayName("should copy every value into a new builder")
    void toBuilder() {
        FlagEvaluationDetails<String> details = FlagEvaluationDetails.<String>builder()
                .flagKey("flag")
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
