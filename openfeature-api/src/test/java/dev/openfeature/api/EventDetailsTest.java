package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventDetailsTest {

    private final ImmutableMetadata metadata =
            ImmutableMetadata.builder().addString("key", "value").build();

    @Test
    @DisplayName("provider event details should carry every value and equal instances with the same values")
    void providerEventDetails() {
        ProviderEventDetails.Builder builder = ProviderEventDetails.builder()
                .flagsChanged(List.of("flag"))
                .message("message")
                .eventMetadata(metadata)
                .errorCode(ErrorCode.GENERAL);
        ProviderEventDetails details = builder.build();

        assertThat(details.flagsChanged()).containsExactly("flag");
        assertThat(details.message()).isEqualTo("message");
        assertThat(details.eventMetadata()).isEqualTo(metadata);
        assertThat(details.errorCode()).isEqualTo(ErrorCode.GENERAL);
        assertThat(details)
                .isEqualTo(details)
                .isEqualTo(builder.build())
                .hasSameHashCodeAs(builder.build())
                .hasToString(builder.build().toString())
                .isNotEqualTo(builder.message("other").build());
    }

    @Test
    @DisplayName("event details should carry every value and equal instances with the same values")
    void eventDetails() {
        EventDetails.Builder builder = EventDetails.builder()
                .flagsChanged(List.of("flag"))
                .message("message")
                .eventMetadata(metadata)
                .errorCode(ErrorCode.GENERAL)
                .domain("domain")
                .providerName("provider");
        EventDetails details = builder.build();

        assertThat(details.flagsChanged()).containsExactly("flag");
        assertThat(details.message()).isEqualTo("message");
        assertThat(details.eventMetadata()).isEqualTo(metadata);
        assertThat(details.errorCode()).isEqualTo(ErrorCode.GENERAL);
        assertThat(details.domain()).isEqualTo("domain");
        assertThat(details.providerName()).isEqualTo("provider");
        assertThat(details)
                .isEqualTo(details)
                .isEqualTo(builder.build())
                .hasSameHashCodeAs(builder.build())
                .hasToString(builder.build().toString())
                .isNotEqualTo(builder.domain("other").build());
    }

    @Test
    @DisplayName("the changed flags should not change after the details are built")
    void immutable() {
        List<String> flags = new ArrayList<>(List.of("flag"));
        ProviderEventDetails details =
                ProviderEventDetails.builder().flagsChanged(flags).build();
        flags.add("other");

        assertThat(details.flagsChanged()).containsExactly("flag");
        assertThatThrownBy(() -> details.flagsChanged().add("other")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("nothing should be set by default")
    void empty() {
        ProviderEventDetails details = ProviderEventDetails.builder().build();
        assertThat(details.flagsChanged()).isNull();
        assertThat(details.eventMetadata()).isNull();
    }

    @Test
    @DisplayName("should copy every value into a new builder, also of a subtype")
    void toBuilder() {
        EventDetails details = EventDetails.builder()
                .flagsChanged(List.of("flag"))
                .message("message")
                .eventMetadata(metadata)
                .errorCode(ErrorCode.GENERAL)
                .domain("domain")
                .providerName("provider")
                .build();
        ProviderEventDetails asProviderEventDetails = details;

        assertThat(asProviderEventDetails.toBuilder().build()).isEqualTo(details);
        assertThat(details.toBuilder().domain("other").build().domain()).isEqualTo("other");

        ProviderEventDetails ofProvider = ProviderEventDetails.builder()
                .message("message")
                .errorCode(ErrorCode.GENERAL)
                .build();
        assertThat(ofProvider.toBuilder().build()).isEqualTo(ofProvider);
    }
}
