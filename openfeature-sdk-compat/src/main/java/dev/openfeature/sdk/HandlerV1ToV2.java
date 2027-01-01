package dev.openfeature.sdk;

import java.util.function.Consumer;

/**
 * Lets the 2.0 engine call a 1.x event handler. Equal to other adapters of the same handler, because handlers are
 * removed by reference.
 */
final class HandlerV1ToV2 implements Consumer<dev.openfeature.api.EventDetails> {
    private final Consumer<EventDetails> handler;

    HandlerV1ToV2(Consumer<EventDetails> handler) {
        this.handler = handler;
    }

    @Override
    public void accept(dev.openfeature.api.EventDetails details) {
        handler.accept(ToV1.of(details));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof HandlerV1ToV2 && handler.equals(((HandlerV1ToV2) o).handler);
    }

    @Override
    public int hashCode() {
        return handler.hashCode();
    }

    @Override
    public String toString() {
        return handler.toString();
    }
}
