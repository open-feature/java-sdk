package dev.openfeature.sdk;

import dev.openfeature.sdk.exceptions.OpenFeatureError;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Converts data of the 1.x types of this package (V1) to the 2.0 API (V2).
 */
final class ToV2 {

    private ToV2() {}

    static dev.openfeature.api.ErrorCode of(ErrorCode code) {
        return code == null ? null : dev.openfeature.api.ErrorCode.valueOf(code.name());
    }

    static dev.openfeature.api.FlagValueType of(FlagValueType type) {
        return dev.openfeature.api.FlagValueType.valueOf(type.name());
    }

    static dev.openfeature.api.ProviderEvent of(ProviderEvent event) {
        return dev.openfeature.api.ProviderEvent.valueOf(event.name());
    }

    static dev.openfeature.api.ProviderState of(ProviderState state) {
        return state == null ? null : dev.openfeature.api.ProviderState.valueOf(state.name());
    }

    static dev.openfeature.api.Value of(Value value) {
        if (value == null) {
            return null;
        }
        if (value.isStructure()) {
            return new dev.openfeature.api.Value(of(value.asStructure()));
        }
        if (value.isList()) {
            List<dev.openfeature.api.Value> list = new ArrayList<>();
            value.asList().forEach(element -> list.add(of(element)));
            return new dev.openfeature.api.Value(list);
        }
        try {
            return new dev.openfeature.api.Value(value.asObject());
        } catch (InstantiationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    // mutable and immutable structures are never equal to each other, so the kind is kept
    private static dev.openfeature.api.Structure of(Structure structure) {
        Map<String, dev.openfeature.api.Value> attributes = values(structure.asUnmodifiableMap());
        return structure instanceof MutableStructure
                ? new dev.openfeature.api.MutableStructure(attributes)
                : new dev.openfeature.api.ImmutableStructure(attributes);
    }

    static dev.openfeature.api.ImmutableMetadata of(ImmutableMetadata metadata) {
        if (metadata == null) {
            return null;
        }
        var builder = dev.openfeature.api.ImmutableMetadata.builder();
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
    static <A, B> dev.openfeature.api.ProviderEvaluation<B> of(ProviderEvaluation<A> evaluation) {
        if (evaluation == null) {
            return null;
        }
        return dev.openfeature.api.ProviderEvaluation.<B>builder()
                .value((B) flagValue(evaluation.getValue()))
                .variant(evaluation.getVariant())
                .reason(evaluation.getReason())
                .errorCode(of(evaluation.getErrorCode()))
                .errorMessage(evaluation.getErrorMessage())
                .flagMetadata(of(evaluation.getFlagMetadata()))
                .build();
    }

    @SuppressWarnings("unchecked")
    static <A, B> dev.openfeature.api.FlagEvaluationDetails<B> of(FlagEvaluationDetails<A> details) {
        return dev.openfeature.api.FlagEvaluationDetails.<B>builder()
                .flagKey(details.getFlagKey())
                .value((B) flagValue(details.getValue()))
                .variant(details.getVariant())
                .reason(details.getReason())
                .errorCode(of(details.getErrorCode()))
                .errorMessage(details.getErrorMessage())
                .flagMetadata(of(details.getFlagMetadata()))
                .build();
    }

    static dev.openfeature.api.ProviderEventDetails of(ProviderEventDetails details) {
        if (details == null) {
            return null;
        }
        return dev.openfeature.api.ProviderEventDetails.builder()
                .flagsChanged(details.getFlagsChanged())
                .message(details.getMessage())
                .eventMetadata(of(details.getEventMetadata()))
                .errorCode(of(details.getErrorCode()))
                .build();
    }

    static dev.openfeature.api.TrackingEventDetails of(TrackingEventDetails details) {
        return details == null
                ? null
                : new dev.openfeature.api.ImmutableTrackingEventDetails(
                        details.getValue().orElse(null), values(details.asUnmodifiableMap()));
    }

    /**
     * Converts an error, and keeps the original as the cause so that {@link ToV1#of(Exception)} can give it back.
     */
    static dev.openfeature.api.exceptions.OpenFeatureError of(OpenFeatureError error) {
        if (error.getCause() instanceof dev.openfeature.api.exceptions.OpenFeatureError) {
            return (dev.openfeature.api.exceptions.OpenFeatureError) error.getCause();
        }
        String message = error.getMessage();
        // errors are user-implemented and may have no code
        switch (error.getErrorCode() == null ? ErrorCode.GENERAL : error.getErrorCode()) {
            case FLAG_NOT_FOUND:
                return new dev.openfeature.api.exceptions.FlagNotFoundError(message, error);
            case PARSE_ERROR:
                return new dev.openfeature.api.exceptions.ParseError(message, error);
            case TYPE_MISMATCH:
                return new dev.openfeature.api.exceptions.TypeMismatchError(message, error);
            case TARGETING_KEY_MISSING:
                return new dev.openfeature.api.exceptions.TargetingKeyMissingError(message, error);
            case INVALID_CONTEXT:
                return new dev.openfeature.api.exceptions.InvalidContextError(message, error);
            case PROVIDER_NOT_READY:
                return new dev.openfeature.api.exceptions.ProviderNotReadyError(message, error);
            case PROVIDER_FATAL:
                return new dev.openfeature.api.exceptions.FatalError(message, error);
            default:
                return new dev.openfeature.api.exceptions.GeneralError(message, error);
        }
    }

    /**
     * Describes an exception 1.x code passes to the error stage of a 2.0 hook.
     */
    static dev.openfeature.api.ErrorDetails<Object> of(HookContext<Object> ctx, Exception exception) {
        boolean hasCode =
                exception instanceof OpenFeatureError && ((OpenFeatureError) exception).getErrorCode() != null;
        return dev.openfeature.api.ErrorDetails.builder()
                .details(dev.openfeature.api.FlagEvaluationDetails.builder()
                        .flagKey(ctx.getFlagKey())
                        .value(flagValue(ctx.getDefaultValue()))
                        .reason(Reason.ERROR.toString())
                        .errorCode(of(hasCode ? ((OpenFeatureError) exception).getErrorCode() : ErrorCode.GENERAL))
                        .errorMessage(exception.getMessage())
                        .build())
                .exception(exception instanceof OpenFeatureError ? of((OpenFeatureError) exception) : exception)
                .build();
    }

    static Map<String, dev.openfeature.api.Value> values(Map<String, Value> values) {
        Map<String, dev.openfeature.api.Value> converted = new HashMap<>();
        values.forEach((key, value) -> converted.put(key, of(value)));
        return converted;
    }

    /**
     * Converts the value of a flag of any type. Everything but {@link Value} is the same in both versions.
     */
    static Object flagValue(Object value) {
        return value instanceof Value ? of((Value) value) : value;
    }

    /**
     * Calls 1.x code on behalf of the 2.0 engine.
     */
    static <T> T call(Supplier<T> call) {
        try {
            return call.get();
        } catch (OpenFeatureError e) {
            throw of(e);
        }
    }
}
