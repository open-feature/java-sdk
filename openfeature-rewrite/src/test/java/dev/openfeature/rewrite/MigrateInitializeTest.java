package dev.openfeature.rewrite;

import static org.openrewrite.java.Assertions.java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MigrateInitializeTest implements RecipeTest {

    private static final String BOTH = "// OpenFeature 2.0: initialize() has to emit PROVIDER_READY before it returns"
            + " and PROVIDER_ERROR before it throws\n";
    private static final String ERROR = "// OpenFeature 2.0: emit PROVIDER_ERROR before initialize() throws,"
            + " with the code PROVIDER_FATAL if it can't recover\n";

    @Test
    void extendsEventProviderAndEmitsReady() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EvaluationContext;\n"
                        + "import dev.openfeature.sdk.FeatureProvider;\n"
                        + "\n"
                        + "abstract class A implements FeatureProvider, AutoCloseable {\n"
                        + "    @Override\n"
                        + "    public void initialize(EvaluationContext ctx) throws Exception {\n"
                        + "        Runnable unrelated = () -> {\n"
                        + "            return;\n"
                        + "        };\n"
                        + "        Thread.sleep(1);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.EvaluationContext;\n"
                        + "import dev.openfeature.api.EventProvider;\n"
                        + "import dev.openfeature.api.ProviderEventDetails;\n"
                        + "\n"
                        + "abstract class A extends EventProvider implements AutoCloseable {\n"
                        + "    " + ERROR
                        + "    @Override\n"
                        + "    public void initialize(EvaluationContext ctx) throws Exception {\n"
                        + "        Runnable unrelated = () -> {\n"
                        + "            return;\n"
                        + "        };\n"
                        + "        Thread.sleep(1);\n"
                        + "        this.emitProviderReady(ProviderEventDetails.builder().build());\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void onlyMarksWhatEndsInSeveralPlaces() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EvaluationContext;\n"
                        + "import dev.openfeature.sdk.EventProvider;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    public void initialize(EvaluationContext ctx, String domain) {\n"
                        + "        if (domain == null) {\n"
                        + "            return;\n"
                        + "        }\n"
                        + "        hashCode();\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.EvaluationContext;\n"
                        + "import dev.openfeature.api.EventProvider;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    " + BOTH
                        + "    public void initialize(EvaluationContext ctx, String domain) {\n"
                        + "        if (domain == null) {\n"
                        + "            return;\n"
                        + "        }\n"
                        + "        hashCode();\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void onlyMarksAProviderThatEmitsEventsItself() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EvaluationContext;\n"
                        + "import dev.openfeature.sdk.EventProvider;\n"
                        + "import dev.openfeature.sdk.ProviderEventDetails;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    public void initialize(EvaluationContext ctx) {\n"
                        + "        connected();\n"
                        + "    }\n"
                        + "\n"
                        + "    void connected() {\n"
                        + "        emitProviderReady(ProviderEventDetails.builder().build());\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.EvaluationContext;\n"
                        + "import dev.openfeature.api.EventProvider;\n"
                        + "import dev.openfeature.api.ProviderEventDetails;\n"
                        + "\n"
                        + "abstract class A extends EventProvider {\n"
                        + "    " + BOTH
                        + "    public void initialize(EvaluationContext ctx) {\n"
                        + "        connected();\n"
                        + "    }\n"
                        + "\n"
                        + "    void connected() {\n"
                        + "        emitProviderReady(ProviderEventDetails.builder().build());\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void marksClassesThatCannotExtendEventProviderAndCallsOnAnyProvider() {
        rewriteRun(java(
                "import dev.openfeature.sdk.EvaluationContext;\n"
                        + "import dev.openfeature.sdk.FeatureProvider;\n"
                        + "\n"
                        + "abstract class A extends Thread implements FeatureProvider {\n"
                        + "    FeatureProvider delegate;\n"
                        + "\n"
                        + "    public void initialize(EvaluationContext ctx) throws Exception {\n"
                        + "        delegate.initialize(ctx);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.EvaluationContext;\n"
                        + "import dev.openfeature.api.FeatureProvider;\n"
                        + "\n"
                        + "// OpenFeature 2.0: only the class EventProvider has initialize(): let the base class extend it, or use the base as a field\n"
                        + "abstract class A extends Thread implements FeatureProvider {\n"
                        + "    FeatureProvider delegate;\n"
                        + "\n"
                        + "    " + BOTH
                        + "    public void initialize(EvaluationContext ctx) throws Exception {\n"
                        + "        // OpenFeature 2.0: only an EventProvider has initialize(), check for it\n"
                        + "        delegate.initialize(ctx);\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void leavesOwnMethodsNamedInitialize() {
        String source = "import dev.openfeature.%1$s.%2$s;\n"
                + "\n"
                + "abstract class A %3$s %2$s {\n"
                + "    void initialize(String config) {\n"
                + "        hashCode();\n"
                + "    }\n"
                + "\n"
                + "    void initialize(String config, int retries) {\n"
                + "        initialize(config);\n"
                + "    }\n"
                + "}\n";
        rewriteRun(java(
                String.format(source, "sdk", "FeatureProvider", "implements"),
                String.format(source, "api", "FeatureProvider", "implements")));
        rewriteRun(java(
                String.format(source, "sdk", "EventProvider", "extends"),
                String.format(source, "api", "EventProvider", "extends")));
    }

    @ParameterizedTest
    @CsvSource({
        "Thread implements FeatureProvider, sdk.FeatureProvider, api.FeatureProvider, '', true",
        "NoOpProvider, sdk.NoOpProvider, core.NoOpProvider, '', true",
        "InMemoryProvider, sdk.providers.memory.InMemoryProvider, core.providers.memory.InMemoryProvider, null, false",
    })
    void onlyMarksClassesWithAnotherBase(String base, String before, String after, String argument, boolean markClass) {
        String source = "import dev.openfeature.%1$s.EvaluationContext;\n"
                + "import dev.openfeature.%2$s;\n"
                + "\n"
                + "%3$s"
                + "abstract class A extends " + base + " {\n"
                + "    A() {\n"
                + "        super(" + argument + ");\n"
                + "    }\n"
                + "\n"
                + "    %4$s"
                + "public void initialize(EvaluationContext ctx) {\n"
                + "        hashCode();\n"
                + "    }\n"
                + "}\n";
        String hint = markClass
                ? "// OpenFeature 2.0: only the class EventProvider has initialize(): let the base class extend it, or use the base as a field\n"
                : "";
        rewriteRun(java(
                String.format(source, "sdk", before, "", ""),
                String.format(source, "api", after, hint, BOTH + "    ")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "while (true) {}",
                "for (; ; ) {}",
                "do {} while (true);",
                "try { throw new RuntimeException(); } finally {}",
                "if (ctx == null) { throw new RuntimeException(); } else { while (true) {} }",
                "synchronized (this) { while (true) {} }",
            })
    void addsNothingWhereItIsNotReached(String last) {
        String source = "import dev.openfeature.%1$s.EvaluationContext;\n"
                + "import dev.openfeature.%1$s.EventProvider;\n"
                + "\n"
                + "abstract class A extends EventProvider {\n"
                + "    %2$s"
                + "public void initialize(EvaluationContext ctx) {\n"
                + "        " + last + "\n"
                + "    }\n"
                + "}\n";
        rewriteRun(java(String.format(source, "sdk", ""), String.format(source, "api", BOTH + "    ")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "if (ctx == null) { throw new RuntimeException(); }",
                "try { hashCode(); } catch (RuntimeException e) { throw e; }",
                "for (String key : ctx.keySet()) {}",
            })
    void addsReadyAfterWhatEnds(String last) {
        String source = "import dev.openfeature.%1$s.EvaluationContext;\n"
                + "import dev.openfeature.%1$s.EventProvider;\n"
                + "%2$s"
                + "\n"
                + "abstract class A extends EventProvider {\n"
                + "    %3$s"
                + "public void initialize(EvaluationContext ctx) {\n"
                + "        " + last + "\n"
                + "%4$s"
                + "    }\n"
                + "}\n";
        rewriteRun(java(
                String.format(source, "sdk", "", "", ""),
                String.format(
                        source,
                        "api",
                        "import dev.openfeature.api.ProviderEventDetails;\n",
                        ERROR + "    ",
                        "        this.emitProviderReady(ProviderEventDetails.builder().build());\n")));
    }

    @Test
    void marksACallOfTheBaseBecauseItEmitsReady() {
        String source = "import dev.openfeature.%1$s.EvaluationContext;\n"
                + "import dev.openfeature.%1$s.EventProvider;\n"
                + "\n"
                + "abstract class A extends EventProvider {\n"
                + "    %2$s"
                + "public void initialize(EvaluationContext ctx) throws Exception {\n"
                + "        %3$s"
                + "super.initialize(ctx);\n"
                + "        hashCode();\n"
                + "    }\n"
                + "}\n";
        String hint = "// OpenFeature 2.0: super.initialize() emits PROVIDER_READY now, so call it last\n        ";
        rewriteRun(java(String.format(source, "sdk", "", ""), String.format(source, "api", BOTH + "    ", hint)));
    }

    @Test
    void leavesProvidersWithoutInitialize() {
        rewriteRun(java(
                "import dev.openfeature.sdk.FeatureProvider;\n\nabstract class A implements FeatureProvider {}\n",
                "import dev.openfeature.api.FeatureProvider;\n\nabstract class A implements FeatureProvider {}\n"));
    }
}
