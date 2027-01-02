package dev.openfeature.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

final class DefaultEventDetails implements EventDetails {
    private final List<String> flagsChanged;
    private final String message;
    private final ImmutableMetadata eventMetadata;
    private final ErrorCode errorCode;
    private final String domain;
    private final String providerName;

    DefaultEventDetails(EventDetails.Builder builder) {
        this.flagsChanged = builder.flagsChanged == null
                ? null
                : Collections.unmodifiableList(new ArrayList<>(builder.flagsChanged));
        this.message = builder.message;
        this.eventMetadata = builder.eventMetadata;
        this.errorCode = builder.errorCode;
        this.domain = builder.domain;
        this.providerName = builder.providerName;
    }

    @Override
    public List<String> flagsChanged() {
        return flagsChanged;
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public ImmutableMetadata eventMetadata() {
        return eventMetadata;
    }

    @Override
    public ErrorCode errorCode() {
        return errorCode;
    }

    @Override
    public String domain() {
        return domain;
    }

    @Override
    public String providerName() {
        return providerName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultEventDetails)) {
            return false;
        }
        DefaultEventDetails that = (DefaultEventDetails) o;
        return Objects.equals(flagsChanged, that.flagsChanged)
                && Objects.equals(message, that.message)
                && Objects.equals(eventMetadata, that.eventMetadata)
                && errorCode == that.errorCode
                && Objects.equals(domain, that.domain)
                && Objects.equals(providerName, that.providerName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(flagsChanged, message, eventMetadata, errorCode, domain, providerName);
    }

    @Override
    public String toString() {
        return "EventDetails{flagsChanged=" + flagsChanged
                + ", message=" + message
                + ", eventMetadata=" + eventMetadata
                + ", errorCode=" + errorCode
                + ", domain=" + domain
                + ", providerName=" + providerName
                + "}";
    }
}
