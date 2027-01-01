package dev.openfeature.core.multiprovider;

import dev.openfeature.api.Metadata;
import java.util.List;
import lombok.Builder;
import lombok.Value;
import lombok.experimental.Accessors;

/**
 * Metadata for {@link MultiProvider}.
 *
 * <p>Contains the multiprovider's own name and a list of the original metadata from each underlying
 * provider.
 */
@Value
@Accessors(fluent = true)
@Builder
public class MultiProviderMetadata implements Metadata {

    String name;
    List<Metadata> originalMetadata;
}
