package dev.openfeature.api;

import java.util.List;

/**
 * The details of an event, as event handlers get it.
 *
 * <p>Two instances built by {@link #builder()} are equal if all their values are equal, and have the same hash code
 * then. An instance of another implementation is never equal to them.
 */
public interface EventDetails extends ProviderEventDetails {

    /**
     * The domain the handler is registered for, or {@code null}.
     */
    String domain();

    /**
     * The name of the provider that emitted the event.
     */
    String providerName();

    /**
     * Creates a builder that starts with the values of this instance.
     */
    @Override
    default Builder toBuilder() {
        return builder()
                .flagsChanged(flagsChanged())
                .message(message())
                .eventMetadata(eventMetadata())
                .errorCode(errorCode())
                .domain(domain())
                .providerName(providerName());
    }

    /**
     * Creates a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link EventDetails}.
     */
    final class Builder extends ProviderEventDetails.Builder {
        String domain;
        String providerName;

        private Builder() {}

        @Override
        public Builder flagsChanged(List<String> flagsChanged) {
            super.flagsChanged(flagsChanged);
            return this;
        }

        @Override
        public Builder message(String message) {
            super.message(message);
            return this;
        }

        @Override
        public Builder eventMetadata(ImmutableMetadata eventMetadata) {
            super.eventMetadata(eventMetadata);
            return this;
        }

        @Override
        public Builder errorCode(ErrorCode errorCode) {
            super.errorCode(errorCode);
            return this;
        }

        public Builder domain(String domain) {
            this.domain = domain;
            return this;
        }

        public Builder providerName(String providerName) {
            this.providerName = providerName;
            return this;
        }

        /**
         * Builds the instance.
         *
         * @return a new {@link EventDetails}
         */
        @Override
        public EventDetails build() {
            return new DefaultEventDetails(this);
        }
    }
}
