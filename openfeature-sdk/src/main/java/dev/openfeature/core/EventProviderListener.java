package dev.openfeature.core;

import dev.openfeature.api.ProviderEvent;
import dev.openfeature.api.ProviderEventDetails;

@FunctionalInterface
interface EventProviderListener {
    void onEmit(ProviderEvent event, ProviderEventDetails details);
}
