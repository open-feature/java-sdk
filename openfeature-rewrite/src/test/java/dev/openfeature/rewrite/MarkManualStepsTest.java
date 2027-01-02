package dev.openfeature.rewrite;

import static org.openrewrite.java.Assertions.java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openrewrite.test.RecipeSpec;

class MarkManualStepsTest implements RecipeTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new MarkManualSteps()).parser(RecipeTest.parser());
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "ProviderEvaluation<String> x | x.setReason(\"r\")      | this type is immutable, change a copy with toBuilder()",
                "FlagEvaluationDetails<?> x   | x.setVariant(\"v\")     | this type is immutable, change a copy with toBuilder()",
                "EventDetails x               | x.setMessage(\"m\")     | this type is immutable, change a copy with toBuilder()",
                "HookContext<String> x        | x.withFlagKey(\"k\")    | contexts are not changed or copied",
                "Awaitable x                  | x.wakeup()              | Awaitable is an interface without wakeup()",
                "FeatureProvider x            | x.getState()            | getState() is gone",
                "java.util.function.Supplier<?> x | x = ProviderEvaluation<String>::new | this type is immutable",
                "java.util.function.Supplier<?> x | x = Awaitable::new | Awaitable is an interface without wakeup()",
                "Object x                     | new Awaitable()         | Awaitable is an interface without wakeup()",
                "Object x                     | new ProviderEvaluation() | this type is immutable, build a new instance",
                "FlagEvaluationOptions.FlagEvaluationOptionsBuilder x | x.clearHooks() | clearHooks() is gone",
            })
    void marksCallsWithoutACounterpart(String parameter, String call, String hint) {
        String before = "import dev.openfeature.sdk.*;\n"
                + "class A {\n"
                + "    void a(" + parameter + ") {\n"
                + "        int i = 1;\n"
                + "        %s" + call + ";\n"
                + "    }\n"
                + "}\n";
        rewriteRun(java(
                String.format(before, ""),
                spec -> spec.after(actual -> {
                    String comment = actual.lines()
                            .filter(line -> line.contains("//"))
                            .findFirst()
                            .orElse("")
                            .trim();
                    org.assertj.core.api.Assertions.assertThat(comment).startsWith("// OpenFeature 2.0: " + hint);
                    return String.format(before, comment + "\n        ");
                })));
    }

    @Test
    void marksAStatementOnceAndAboveItsOtherComments() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void a(ProviderEvaluation<String> x) {\n"
                        + "        // from the cache\n"
                        + "        if (x != null) {\n"
                        + "            x.setReason(\"CACHED\");\n"
                        + "        } else x.setReason(null);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "class A {\n"
                        + "    void a(ProviderEvaluation<String> x) {\n"
                        + "        // OpenFeature 2.0: this type is immutable, change a copy with toBuilder()\n"
                        + "        // from the cache\n"
                        + "        if (x != null) {\n"
                        + "            // OpenFeature 2.0: this type is immutable, change a copy with toBuilder()\n"
                        + "            x.setReason(\"CACHED\");\n"
                        + "        } else x.setReason(null);\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void marksAnOverriddenState() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EventProvider;\n"
                        + "import dev.openfeature.sdk.ProviderState;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    public ProviderState getState() {\n"
                        + "        return ProviderState.READY;\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.sdk.EventProvider;\n"
                        + "import dev.openfeature.sdk.ProviderState;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    // OpenFeature 2.0: getState() is gone, the SDK keeps the state, see Client.getProviderState()\n"
                        + "    public ProviderState getState() {\n"
                        + "        return ProviderState.READY;\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void marksSubclasses() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "\n"
                        + "/** Javadoc. */\n"
                        + "class A extends ProviderEvaluation<String> {}\n",
                "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "\n"
                        + "// OpenFeature 2.0: this type is an interface now, don't extend it, use its builder()\n"
                        + "/** Javadoc. */\n"
                        + "class A extends ProviderEvaluation<String> {}\n"));
    }

    @Test
    void marksAFileOnceForATypeWithoutSuccessorAndKeepsTheType() {
        rewriteRun(
                spec -> spec.recipe(RecipeTest.recipe("MigrateSourcesTo2_0")),
                java(
                        "import dev.openfeature.sdk.Value;\n"
                                + "import dev.openfeature.sdk.internal.TriConsumer;\n"
                                + "\n"
                                + "class A {\n"
                                + "    TriConsumer<Value, String, String> a;\n"
                                + "    TriConsumer<Value, String, String> b;\n"
                                + "}\n",
                        "import dev.openfeature.api.Value;\n"
                                + "import dev.openfeature.sdk.internal.TriConsumer;\n"
                                + "\n"
                                + "// OpenFeature 2.0: TriConsumer is internal and has no successor, bring your own\n"
                                + "class A {\n"
                                + "    TriConsumer<Value, String, String> a;\n"
                                + "    TriConsumer<Value, String, String> b;\n"
                                + "}\n"));
    }
}
