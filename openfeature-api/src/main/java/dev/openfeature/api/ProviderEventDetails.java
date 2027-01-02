package dev.openfeature.api;

import java.util.List;

/**
 * The details of an event, as the provider emits it.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 */
public interface ProviderEventDetails {

    /**
     * The keys of the flags that changed, or {@code null} if the provider did not say.
     */
    List<String> flagsChanged();

    /**
     * A message for humans, or {@code null}.
     */
    String message();

    /**
     * Additional data, or {@code null}.
     */
    ImmutableMetadata eventMetadata();

    /**
     * The error code of an error event, or {@code null}.
     */
    ErrorCode errorCode();

    /**
     * Creates a builder that starts with the values of this instance.
     */
    default Builder toBuilder() {
        return builder()
                .flagsChanged(flagsChanged())
                .message(message())
                .eventMetadata(eventMetadata())
                .errorCode(errorCode());
    }

    /**
     * Creates a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link ProviderEventDetails}.
     */
    class Builder {
        List<String> flagsChanged;
        String message;
        ImmutableMetadata eventMetadata;
        ErrorCode errorCode;

        // only EventDetails extends it
        Builder() {}

        public Builder flagsChanged(List<String> flagsChanged) {
            this.flagsChanged = flagsChanged;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder eventMetadata(ImmutableMetadata eventMetadata) {
            this.eventMetadata = eventMetadata;
            return this;
        }

        public Builder errorCode(ErrorCode errorCode) {
            this.errorCode = errorCode;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link ProviderEventDetails}
         */
        public ProviderEventDetails build() {
            return new DefaultProviderEventDetails(this);
        }
    }
}
