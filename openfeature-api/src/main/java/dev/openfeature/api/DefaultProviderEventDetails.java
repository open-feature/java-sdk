package dev.openfeature.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

final class DefaultProviderEventDetails implements ProviderEventDetails {
    private final List<String> flagsChanged;
    private final String message;
    private final ImmutableMetadata eventMetadata;
    private final ErrorCode errorCode;

    DefaultProviderEventDetails(ProviderEventDetails.Builder builder) {
        this.flagsChanged = builder.flagsChanged == null
                ? null
                : Collections.unmodifiableList(new ArrayList<>(builder.flagsChanged));
        this.message = builder.message;
        this.eventMetadata = builder.eventMetadata;
        this.errorCode = builder.errorCode;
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
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DefaultProviderEventDetails)) {
            return false;
        }
        DefaultProviderEventDetails that = (DefaultProviderEventDetails) o;
        return Objects.equals(flagsChanged, that.flagsChanged)
                && Objects.equals(message, that.message)
                && Objects.equals(eventMetadata, that.eventMetadata)
                && errorCode == that.errorCode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(flagsChanged, message, eventMetadata, errorCode);
    }

    @Override
    public String toString() {
        return "ProviderEventDetails{flagsChanged=" + flagsChanged
                + ", message=" + message
                + ", eventMetadata=" + eventMetadata
                + ", errorCode=" + errorCode
                + "}";
    }
}
