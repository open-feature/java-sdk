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
     * Creates a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link EventDetails}.
     */
    final class Builder {
        List<String> flagsChanged;
        String message;
        ImmutableMetadata eventMetadata;
        ErrorCode errorCode;
        String domain;
        String providerName;

        private Builder() {}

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
        public EventDetails build() {
            return new DefaultEventDetails(this);
        }
    }
}
