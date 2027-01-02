package dev.openfeature.rewrite;

/**
 * What the template in {@link UseBuilders} needs to know of the 1.x API, so that the recipe does not depend on a
 * version of the SDK.
 */
final class Stubs {

    private static final String BUILDER_METHODS = "public %1$s value(T value) { return null; }"
            + "public %1$s variant(String variant) { return null; }"
            + "public %1$s reason(String reason) { return null; }"
            + "public %1$s errorCode(ErrorCode errorCode) { return null; }"
            + "public %1$s errorMessage(String errorMessage) { return null; }"
            + "public %1$s flagMetadata(ImmutableMetadata flagMetadata) { return null; }";

    static final String[] SOURCES = {
        "package dev.openfeature.sdk; public enum ErrorCode {}",
        "package dev.openfeature.sdk; public class ImmutableMetadata {}",
        "package dev.openfeature.sdk; public interface BaseEvaluation<T> {}",
        "package dev.openfeature.sdk; public class ProviderEvaluation<T> implements BaseEvaluation<T> {"
                + "public static <T> ProviderEvaluationBuilder<T, ?, ?> builder() { return null; }"
                + "public abstract static class ProviderEvaluationBuilder<T, C extends ProviderEvaluation<T>,"
                + " B extends ProviderEvaluationBuilder<T, C, B>> {"
                + String.format(BUILDER_METHODS, "B")
                + "public abstract C build(); } }",
        "package dev.openfeature.sdk; public class FlagEvaluationDetails<T> implements BaseEvaluation<T> {"
                + "public static <T> FlagEvaluationDetailsBuilder<T> builder() { return null; }"
                + "public static class FlagEvaluationDetailsBuilder<T> {"
                + "public FlagEvaluationDetailsBuilder<T> flagKey(String flagKey) { return null; }"
                + String.format(BUILDER_METHODS, "FlagEvaluationDetailsBuilder<T>")
                + "public FlagEvaluationDetails<T> build() { return null; } } }"
    };

    private Stubs() {}
}
