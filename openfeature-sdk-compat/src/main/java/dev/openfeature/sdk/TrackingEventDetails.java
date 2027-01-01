package dev.openfeature.sdk;

import java.util.Optional;

/**
 * Data pertinent to a particular tracking event.
 *
 * @deprecated Use {@link dev.openfeature.api.TrackingEventDetails}.
 */
@Deprecated
public interface TrackingEventDetails extends Structure {

    /**
     * Returns the optional numeric tracking value.
     */
    Optional<Number> getValue();
}
