package dev.openfeature.sdk;

@FunctionalInterface
interface EventProviderListener {
    void onEmit(ProviderEvent event, ProviderEventDetails details);

    /** Establish initialization state without invoking API handlers or waiting for event delivery. */
    default void onInitializationEvent(ProviderEvent event, ProviderEventDetails details) {}
}
