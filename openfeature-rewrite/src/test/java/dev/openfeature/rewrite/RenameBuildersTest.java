package dev.openfeature.rewrite;

import static org.openrewrite.java.Assertions.java;

import org.junit.jupiter.api.Test;

class RenameBuildersTest implements RecipeTest {

    @Test
    void keepsTheOuterClassAndDropsTypeArgumentsOfLombok() {
        rewriteRun(java(
                "import dev.openfeature.sdk.HookContext.HookContextBuilder;\n"
                        + "import dev.openfeature.sdk.ImmutableMetadata;\n"
                        + "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "import dev.openfeature.sdk.ProviderEventDetails;\n"
                        + "\n"
                        + "class A<X> {\n"
                        + "    ProviderEvaluation.ProviderEvaluationBuilder<X, ?, ?> a = ProviderEvaluation.<X>builder();\n"
                        + "    ProviderEventDetails.ProviderEventDetailsBuilder<?, ?> b = ProviderEventDetails.builder();\n"
                        + "    ImmutableMetadata.ImmutableMetadataBuilder c = ImmutableMetadata.builder();\n"
                        + "    HookContextBuilder<X> d;\n"
                        + "}\n",
                "import dev.openfeature.api.HookContext;\n"
                        + "import dev.openfeature.api.ImmutableMetadata;\n"
                        + "import dev.openfeature.api.ProviderEvaluation;\n"
                        + "import dev.openfeature.api.ProviderEventDetails;\n"
                        + "\n"
                        + "class A<X> {\n"
                        + "    ProviderEvaluation.Builder<X> a = ProviderEvaluation.<X>builder();\n"
                        + "    ProviderEventDetails.Builder b = ProviderEventDetails.builder();\n"
                        + "    ImmutableMetadata.Builder c = ImmutableMetadata.builder();\n"
                        + "    HookContext.Builder<X> d;\n"
                        + "}\n"));
    }

    @Test
    void leavesNoImportOfA1xBuilderBehind() {
        rewriteRun(java(
                "import dev.openfeature.sdk.*;\n"
                        + "\n"
                        + "class A {\n"
                        + "    ProviderEventDetails.ProviderEventDetailsBuilder<?, ?> a = ProviderEventDetails.builder();\n"
                        + "}\n",
                "import dev.openfeature.api.ProviderEventDetails;\n"
                        + "\n"
                        + "class A {\n"
                        + "    ProviderEventDetails.Builder a = ProviderEventDetails.builder();\n"
                        + "}\n"));
    }

    @Test
    void keepsToBuilder() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EventDetails;\n"
                        + "\n"
                        + "class A {\n"
                        + "    EventDetails a(EventDetails details) {\n"
                        + "        return details.toBuilder().message(\"m\").build();\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.EventDetails;\n"
                        + "\n"
                        + "class A {\n"
                        + "    EventDetails a(EventDetails details) {\n"
                        + "        return details.toBuilder().message(\"m\").build();\n"
                        + "    }\n"
                        + "}\n"));
    }
}
