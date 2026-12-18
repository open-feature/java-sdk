package dev.openfeature.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DefaultHookDataTest {

    @Test
    void shouldStoreAndRetrieveValues() {
        var hookData = new DefaultHookData();

        hookData.set("key1", "value1");
        hookData.set("key2", 42);
        hookData.set("key3", true);

        assertEquals("value1", hookData.get("key1"));
        assertEquals(42, hookData.get("key2"));
        assertEquals(true, hookData.get("key3"));
    }

    @Test
    void shouldReturnNullForMissingKeys() {
        var hookData = new DefaultHookData();

        assertNull(hookData.get("nonexistent"));
    }

    @Test
    void shouldSupportTypeSafeRetrieval() {
        var hookData = new DefaultHookData();

        hookData.set("string", "hello");
        hookData.set("integer", 123);
        hookData.set("boolean", false);

        assertEquals("hello", hookData.get("string", String.class));
        assertEquals(Integer.valueOf(123), hookData.get("integer", Integer.class));
        assertEquals(Boolean.FALSE, hookData.get("boolean", Boolean.class));
    }

    @Test
    void shouldReturnNullForMissingKeysWithType() {
        var hookData = new DefaultHookData();

        assertNull(hookData.get("missing", String.class));
    }

    @Test
    void shouldThrowClassCastExceptionForWrongType() {
        var hookData = new DefaultHookData();

        hookData.set("string", "not a number");

        assertThrows(ClassCastException.class, () -> {
            hookData.get("string", Integer.class);
        });
    }

    @Test
    void shouldOverwriteExistingValues() {
        var hookData = new DefaultHookData();

        hookData.set("key", "original");
        assertEquals("original", hookData.get("key"));

        hookData.set("key", "updated");
        assertEquals("updated", hookData.get("key"));
    }

    @Test
    void shouldPromoteAfterOverwritingTheFirstEntry() {
        var hookData = new DefaultHookData();

        hookData.set("key1", "original");
        hookData.set("key1", "updated");
        hookData.set("key2", "second");

        assertEquals("updated", hookData.get("key1"));
        assertEquals("second", hookData.get("key2"));
    }

    @Test
    void shouldSupportNullValues() {
        var hookData = new DefaultHookData();

        hookData.set("nullKey", null);
        assertNull(hookData.get("nullKey"));
        assertNull(hookData.get("nullKey", String.class));
    }

    @Test
    void shouldSupportNullKeysBeforeAndAfterPromotion() {
        var hookData = new DefaultHookData();

        hookData.set(null, "first");
        assertEquals("first", hookData.get(null));
        assertNull(hookData.get("key"));

        hookData.set("key", "second");
        assertEquals("first", hookData.get(null));
        assertEquals("second", hookData.get("key"));
    }
}
