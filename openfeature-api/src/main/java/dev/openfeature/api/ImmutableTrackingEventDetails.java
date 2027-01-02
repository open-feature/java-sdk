package dev.openfeature.api;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * ImmutableTrackingEventDetails represents data pertinent to a particular tracking event.
 */
public class ImmutableTrackingEventDetails implements TrackingEventDetails {

    private final ImmutableStructure structure;

    private final Number value;

    public ImmutableTrackingEventDetails() {
        this.value = null;
        this.structure = new ImmutableStructure();
    }

    public ImmutableTrackingEventDetails(final Number value) {
        this.value = value;
        this.structure = new ImmutableStructure();
    }

    public ImmutableTrackingEventDetails(final Number value, final Map<String, Value> attributes) {
        this.value = value;
        this.structure = new ImmutableStructure(attributes);
    }

    /**
     * Returns the optional tracking value.
     */
    public Optional<Number> getValue() {
        return Optional.ofNullable(value);
    }

    @Override
    public Value getValue(String key) {
        return structure.getValue(key);
    }

    @Override
    public boolean isEmpty() {
        return structure.isEmpty();
    }

    @Override
    public Set<String> keySet() {
        return structure.keySet();
    }

    @Override
    public Map<String, Value> asMap() {
        return structure.asMap();
    }

    @Override
    public Map<String, Value> asUnmodifiableMap() {
        return structure.asUnmodifiableMap();
    }

    @Override
    public Map<String, Object> asObjectMap() {
        return structure.asObjectMap();
    }
}
