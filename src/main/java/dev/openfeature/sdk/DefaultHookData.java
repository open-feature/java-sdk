package dev.openfeature.sdk;

import java.util.Map;
import java.util.Objects;

/**
 * Default implementation of HookData.
 */
public class DefaultHookData implements HookData {
    // Holds null, a {key, value} array for one entry, or a map for two or more entries.
    // One field keeps the object small for the many hooks that never set data.
    private Object data;

    @Override
    @SuppressWarnings("unchecked")
    public void set(String key, Object value) {
        if (data == null) {
            data = new Object[] {key, value};
        } else if (data instanceof Object[]) {
            Object[] entry = (Object[]) data;
            if (Objects.equals(entry[0], key)) {
                entry[1] = value;
            } else {
                Map<String, Object> map = HashMapUtils.forEntries(2);
                map.put((String) entry[0], entry[1]);
                map.put(key, value);
                data = map;
            }
        } else {
            ((Map<String, Object>) data).put(key, value);
        }
    }

    @Override
    public Object get(String key) {
        if (data == null) {
            return null;
        }
        if (data instanceof Object[]) {
            Object[] entry = (Object[]) data;
            return Objects.equals(entry[0], key) ? entry[1] : null;
        }
        return ((Map<?, ?>) data).get(key);
    }

    @Override
    public <T> T get(String key, Class<T> type) {
        Object value = get(key);
        if (value == null) {
            return null;
        }
        if (!type.isInstance(value)) {
            throw new ClassCastException("Value for key '" + key + "' is not of type " + type.getName());
        }
        return type.cast(value);
    }
}
