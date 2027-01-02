package dev.openfeature.sdk;

import dev.openfeature.core.internal.ProviderStateMessages;
import dev.openfeature.sdk.exceptions.ExceptionUtils;
import dev.openfeature.sdk.exceptions.FatalError;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Converts data of the 2.0 API (V2) to the 1.x types of this package (V1).
 */
final class ToV1 {

    private ToV1() {}

    static ErrorCode of(dev.openfeature.api.ErrorCode code) {
        return code == null ? null : ErrorCode.valueOf(code.name());
    }

    static FlagValueType of(dev.openfeature.api.FlagValueType type) {
        return FlagValueType.valueOf(type.name());
    }

    static ProviderState of(dev.openfeature.api.ProviderState state) {
        return state == null ? null : ProviderState.valueOf(state.name());
    }

    static Value of(dev.openfeature.api.Value value) {
        if (value == null) {
            return null;
        }
        if (value.isStructure()) {
            return new Value(of(value.asStructure()));
        }
        if (value.isList()) {
            List<Value> list = new ArrayList<>();
            value.asList().forEach(element -> list.add(of(element)));
            return new Value(list);
        }
        try {
            return new Value(value.asObject());
        } catch (InstantiationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static Structure of(dev.openfeature.api.Structure structure) {
        Map<String, Value> attributes = values(structure.asUnmodifiableMap());
        return structure instanceof dev.openfeature.api.MutableStructure
                ? new MutableStructure(attributes)
                : new ImmutableStructure(attributes);
    }

    static ImmutableMetadata of(dev.openfeature.api.ImmutableMetadata metadata) {
        if (metadata == null) {
            return null;
        }
        var builder = ImmutableMetadata.builder();
        metadata.asUnmodifiableMap().forEach((key, value) -> {
            if (value instanceof Integer) {
                builder.addInteger(key, (Integer) value);
            } else if (value instanceof Long) {
                builder.addLong(key, (Long) value);
            } else if (value instanceof Float) {
                builder.addFloat(key, (Float) value);
            } else if (value instanceof Double) {
                builder.addDouble(key, (Double) value);
            } else if (value instanceof Boolean) {
                builder.addBoolean(key, (Boolean) value);
            } else {
                builder.addString(key, (String) value);
            }
        });
        return builder.build();
    }

    @SuppressWarnings("unchecked")
    static <A, B> ProviderEvaluation<B> of(dev.openfeature.api.ProviderEvaluation<A> evaluation) {
        if (evaluation == null) {
            return null;
        }
        return ProviderEvaluation.<B>builder()
                .value((B) flagValue(evaluation.value()))
                .variant(evaluation.variant())
                .reason(evaluation.reason())
                .errorCode(of(evaluation.errorCode()))
                .errorMessage(evaluation.errorMessage())
                .flagMetadata(of(evaluation.flagMetadata()))
                .build();
    }

    @SuppressWarnings("unchecked")
    static <A, B> FlagEvaluationDetails<B> of(dev.openfeature.api.FlagEvaluationDetails<A> details) {
        return FlagEvaluationDetails.<B>builder()
                .flagKey(details.flagKey())
                .value((B) flagValue(details.value()))
                .variant(details.variant())
                .reason(details.reason())
                .errorCode(of(details.errorCode()))
                .errorMessage(details.errorMessage())
                .flagMetadata(of(details.flagMetadata()))
                .build();
    }

    static EventDetails of(dev.openfeature.api.EventDetails details) {
        return EventDetails.builder()
                .domain(details.domain())
                .providerName(details.providerName())
                .flagsChanged(details.flagsChanged())
                .message(details.message())
                .eventMetadata(of(details.eventMetadata()))
                .errorCode(of(details.errorCode()))
                .build();
    }

    static TrackingEventDetails of(dev.openfeature.api.TrackingEventDetails details) {
        return details == null
                ? null
                : new ImmutableTrackingEventDetails(
                        details.getValue().orElse(null), values(details.asUnmodifiableMap()));
    }

    /**
     * Converts an error if it is one of the 2.0 API. Other exceptions are the same in both versions.
     */
    static Exception of(Exception exception) {
        return exception instanceof dev.openfeature.api.exceptions.OpenFeatureError
                ? of((dev.openfeature.api.exceptions.OpenFeatureError) exception)
                : exception;
    }

    /**
     * Returns what a 1.x hook gets as error: the thrown exception, or one made from code and message as 1.x did it.
     */
    static Exception of(dev.openfeature.api.ErrorDetails<?> error) {
        if (error.exception().isPresent()) {
            return of(error.exception().get());
        }
        // 1.x made a GeneralError of this code if it came from the provider, and a FatalError if it came from its state
        if (error.errorCode() == dev.openfeature.api.ErrorCode.PROVIDER_FATAL
                && ProviderStateMessages.FATAL.equals(error.errorMessage())) {
            return new FatalError(error.errorMessage());
        }
        return ExceptionUtils.instantiateErrorByErrorCode(of(error.errorCode()), error.errorMessage());
    }

    static OpenFeatureError of(dev.openfeature.api.exceptions.OpenFeatureError error) {
        if (error.getCause() instanceof OpenFeatureError) {
            return (OpenFeatureError) error.getCause();
        }
        // errors are user-implemented and may have no code
        ErrorCode code = error.getErrorCode() == null ? ErrorCode.GENERAL : of(error.getErrorCode());
        OpenFeatureError converted = code == ErrorCode.PROVIDER_FATAL
                ? new FatalError(error.getMessage())
                : ExceptionUtils.instantiateErrorByErrorCode(code, error.getMessage());
        converted.initCause(error.getCause() == null ? error : error.getCause());
        return converted;
    }

    static Map<String, Value> values(Map<String, dev.openfeature.api.Value> values) {
        Map<String, Value> converted = new HashMap<>();
        values.forEach((key, value) -> converted.put(key, of(value)));
        return converted;
    }

    static Object flagValue(Object value) {
        return value instanceof dev.openfeature.api.Value ? of((dev.openfeature.api.Value) value) : value;
    }

    /**
     * Calls the 2.0 engine on behalf of 1.x code.
     */
    static <T> T call(Supplier<T> call) {
        try {
            return call.get();
        } catch (dev.openfeature.api.exceptions.OpenFeatureError e) {
            throw of(e);
        }
    }
}
