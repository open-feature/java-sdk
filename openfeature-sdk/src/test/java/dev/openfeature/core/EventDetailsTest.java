package dev.openfeature.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.EventDetails;
import dev.openfeature.api.ImmutableMetadata;
import dev.openfeature.api.ProviderEventDetails;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventDetailsTest {

    @Test
    @DisplayName("should carry the error code a provider set, so API-level handlers can see it")
    void shouldCopyErrorCode() {
        ProviderEventDetails providerEventDetails = ProviderEventDetails.builder()
                .errorCode(ErrorCode.PROVIDER_NOT_READY)
                .build();

        EventDetails details = DefaultOpenFeatureAPI.toEventDetails(providerEventDetails, "provider", null);

        assertThat(details.errorCode()).isEqualTo(ErrorCode.PROVIDER_NOT_READY);
    }

    @Test
    @DisplayName("should leave the error code unset when the provider did not set one")
    void shouldLeaveErrorCodeUnsetWhenAbsent() {
        EventDetails details = DefaultOpenFeatureAPI.toEventDetails(
                ProviderEventDetails.builder().build(), "provider", null);

        assertThat(details.errorCode()).isNull();
    }

    @Test
    @DisplayName("should carry every field of the provider event details")
    void shouldCopyEveryField() {
        ImmutableMetadata metadata =
                ImmutableMetadata.builder().addString("key", "value").build();
        ProviderEventDetails providerEventDetails = ProviderEventDetails.builder()
                .flagsChanged(Arrays.asList("flag1", "flag2"))
                .message("message")
                .eventMetadata(metadata)
                .errorCode(ErrorCode.GENERAL)
                .build();

        EventDetails details = DefaultOpenFeatureAPI.toEventDetails(providerEventDetails, "provider", "domain");

        assertThat(details.flagsChanged()).isEqualTo(providerEventDetails.flagsChanged());
        assertThat(details.message()).isEqualTo(providerEventDetails.message());
        assertThat(details.eventMetadata()).isEqualTo(providerEventDetails.eventMetadata());
        assertThat(details.errorCode()).isEqualTo(providerEventDetails.errorCode());
        assertThat(details.providerName()).isEqualTo("provider", null);
        assertThat(details.domain()).isEqualTo("domain");
    }
}
