package dev.openfeature.rewrite;

import static org.openrewrite.java.Assertions.java;

import org.junit.jupiter.api.Test;
import org.openrewrite.test.RecipeSpec;

/** The result of this step alone is still 1.x code. */
class UseBuildersTest implements RecipeTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseBuilders()).parser(RecipeTest.parser());
    }

    @Test
    void convertsSettersAfterTheConstructor() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    ProviderEvaluation<String> a(String value) {\n"
                        + "        ProviderEvaluation<String> result = new ProviderEvaluation<>();\n"
                        + "        result.setValue(value);\n"
                        + "        result.setReason(\"STATIC\");\n"
                        + "        return result;\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    ProviderEvaluation<String> a(String value) {\n"
                        + "        ProviderEvaluation<String> result = ProviderEvaluation.<String>builder()\n"
                        + "                .value(value)\n"
                        + "                .reason(\"STATIC\")\n"
                        + "                .build();\n"
                        + "        return result;\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void convertsTheConstructorWithAllArguments() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ErrorCode;\n"
                        + "import dev.openfeature.sdk.FlagEvaluationDetails;\n"
                        + "import dev.openfeature.sdk.ImmutableMetadata;\n"
                        + "class A<X> {\n"
                        + "    FlagEvaluationDetails<X> a(X x) {\n"
                        + "        return new FlagEvaluationDetails<>(\n"
                        + "                \"key\", x, null, \"r\", ErrorCode.GENERAL, null, ImmutableMetadata.EMPTY);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.ErrorCode;\n"
                        + "import dev.openfeature.sdk.FlagEvaluationDetails;\n"
                        + "import dev.openfeature.sdk.ImmutableMetadata;\n"
                        + "class A<X> {\n"
                        + "    FlagEvaluationDetails<X> a(X x) {\n"
                        + "        return FlagEvaluationDetails.<X>builder()\n"
                        + "                .flagKey(\"key\")\n"
                        + "                .value(x)\n"
                        + "                .variant(null)\n"
                        + "                .reason(\"r\")\n"
                        + "                .errorCode(ErrorCode.GENERAL)\n"
                        + "                .errorMessage(null)\n"
                        + "                .flagMetadata(ImmutableMetadata.EMPTY)\n"
                        + "                .build();\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void takesTheTypeThatIsWrittenOrInferred() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void use(ProviderEvaluation<?> evaluation) {}\n"
                        + "    void a() {\n"
                        + "        use(new ProviderEvaluation<Integer>());\n"
                        + "        use(new ProviderEvaluation<>(\"x\", null, null, null, null, null));\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void use(ProviderEvaluation<?> evaluation) {}\n"
                        + "    void a() {\n"
                        + "        use(ProviderEvaluation.<Integer>builder().build());\n"
                        + "        use(ProviderEvaluation.<String>builder()\n"
                        + "                .value(\"x\")\n"
                        + "                .variant(null)\n"
                        + "                .reason(null)\n"
                        + "                .errorCode(null)\n"
                        + "                .errorMessage(null)\n"
                        + "                .flagMetadata(null)\n"
                        + "                .build());\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void stopsAtTheFirstStatementThatIsNotASimpleSetter() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void a() {\n"
                        + "        ProviderEvaluation<String> e = new ProviderEvaluation<>();\n"
                        + "        e.setValue(\"a\");\n"
                        + "        e.setVariant(e.getValue());\n"
                        + "        e.setReason(\"r\");\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void a() {\n"
                        + "        ProviderEvaluation<String> e = ProviderEvaluation.<String>builder()\n"
                        + "                .value(\"a\")\n"
                        + "                .build();\n"
                        + "        e.setVariant(e.getValue());\n"
                        + "        e.setReason(\"r\");\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void leavesWhatItWouldHaveToGuess() {
        rewriteRun(java("import dev.openfeature.sdk.ProviderEvaluation;\n"
                + "class A {\n"
                + "    void a() {\n"
                + "        ProviderEvaluation raw = new ProviderEvaluation();\n"
                + "        ProviderEvaluation<String> subclass = new ProviderEvaluation<String>() {};\n"
                + "    }\n"
                + "}\n"));
    }

    @Test
    void leavesOtherTypesWithTheSameNames() {
        rewriteRun(
                java("package other; public class ProviderEvaluation<T> { public void setValue(T value) {} }"),
                java("import other.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void a() {\n"
                        + "        ProviderEvaluation<String> e = new ProviderEvaluation<>();\n"
                        + "        e.setValue(\"a\");\n"
                        + "    }\n"
                        + "}\n"));
    }
}
