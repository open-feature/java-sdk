package dev.openfeature.sdk;

/**
 * An extension point which can run around flag resolution. They are intended to be used as a way to add custom logic
 * to the lifecycle of flag evaluation.
 *
 * @see Hook
 * @deprecated Use {@link dev.openfeature.api.LongHook}.
 */
@Deprecated
public interface LongHook extends Hook<Long> {

    @Override
    default boolean supportsFlagValueType(FlagValueType flagValueType) {
        return FlagValueType.LONG == flagValueType;
    }
}
