package dev.openfeature.sdk;

/**
 * An extension point which can run around flag resolution. They are intended to be used as a way to add custom logic
 * to the lifecycle of flag evaluation.
 *
 * @see Hook
 * @deprecated Use {@link dev.openfeature.api.ObjectHook}.
 */
@Deprecated
public interface ObjectHook extends Hook<Object> {

    @Override
    default boolean supportsFlagValueType(FlagValueType flagValueType) {
        return FlagValueType.OBJECT == flagValueType;
    }
}
