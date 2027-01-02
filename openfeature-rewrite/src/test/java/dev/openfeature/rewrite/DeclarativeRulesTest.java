package dev.openfeature.rewrite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openrewrite.Recipe;
import org.openrewrite.java.ChangeMethodName;
import org.openrewrite.java.ChangeType;

/** Checks the rules in the YAML against both APIs, and how they work on sources. */
class DeclarativeRulesTest implements RecipeTest {

    private static final Map<String, String> TYPES = rules("ChangeTypes", ChangeType.class)
            .collect(Collectors.toMap(
                    ChangeType::getOldFullyQualifiedTypeName, ChangeType::getNewFullyQualifiedTypeName));

    private static <T extends Recipe> Stream<T> rules(String recipe, Class<T> type) {
        return RecipeTest.recipe(recipe).getRecipeList().stream().map(type::cast);
    }

    @Test
    void everyPublicTypeIsMovedToAnExistingOneOrHasAHint() throws ClassNotFoundException {
        for (String type : TYPES.values()) {
            Class.forName(type);
        }
        Set<String> publicTypes = new ClassFileImporter()
                .importPackages("dev.openfeature.sdk").stream()
                        .filter(type ->
                                type.isTopLevelClass() && type.getModifiers().contains(JavaModifier.PUBLIC))
                        .map(JavaClass::getName)
                        .filter(type -> !MarkManualSteps.isRemoved(type))
                        .collect(Collectors.toSet());

        assertThat(TYPES.keySet()).containsExactlyInAnyOrderElementsOf(publicTypes);
    }

    @Test
    void everyAccessorExistsInBothVersions() {
        rules("RenameAccessors", ChangeMethodName.class).forEach(rule -> {
            String[] pattern = rule.getMethodPattern().split("[ (]");
            assertThat(methodsOf(pattern[0])).contains(pattern[1]);
            assertThat(methodsOf(TYPES.get(pattern[0]))).contains(rule.getNewMethodName());
        });
    }

    /** Except for getState, which has no counterpart and gets a hint. */
    @Test
    void everyGetterThatIsGoneIsRenamed() {
        Set<String> renamed = rules("RenameAccessors", ChangeMethodName.class)
                .map(ChangeMethodName::getMethodPattern)
                .collect(Collectors.toSet());

        TYPES.forEach((before, after) -> methodsOf(before).stream()
                .filter(method -> method.matches("(get(?!Class$|State$)|is)[A-Z].*")
                        && !methodsOf(after).contains(method))
                .forEach(method -> assertThat(renamed)
                        .as(before + "." + method)
                        .anyMatch(pattern -> pattern.endsWith(" " + method + "()")
                                && isSuperType(pattern.substring(0, pattern.indexOf(' ')), before))));
    }

    @Test
    void renamesCallsReferencesAndImplementations() {
        rewriteRun(java(
                "import dev.openfeature.sdk.ClientMetadata;\n"
                        + "import dev.openfeature.sdk.Metadata;\n"
                        + "import dev.openfeature.sdk.ProviderEvaluation;\n"
                        + "import java.util.function.Function;\n"
                        + "\n"
                        + "class A implements Metadata {\n"
                        + "    Function<ProviderEvaluation<String>, String> reference = ProviderEvaluation::getValue;\n"
                        + "\n"
                        + "    @Override\n"
                        + "    public String getName() {\n"
                        + "        return \"a\";\n"
                        + "    }\n"
                        + "\n"
                        + "    String b(ClientMetadata client) {\n"
                        + "        return getName() + client.getName() + new Other().getName();\n"
                        + "    }\n"
                        + "\n"
                        + "    static class Other {\n"
                        + "        String getName() {\n"
                        + "            return \"b\";\n"
                        + "        }\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.ClientMetadata;\n"
                        + "import dev.openfeature.api.Metadata;\n"
                        + "import dev.openfeature.api.ProviderEvaluation;\n"
                        + "import java.util.function.Function;\n"
                        + "\n"
                        + "class A implements Metadata {\n"
                        + "    Function<ProviderEvaluation<String>, String> reference = ProviderEvaluation::value;\n"
                        + "\n"
                        + "    @Override\n"
                        + "    public String name() {\n"
                        + "        return \"a\";\n"
                        + "    }\n"
                        + "\n"
                        + "    String b(ClientMetadata client) {\n"
                        + "        return name() + client.domain() + new Other().getName();\n"
                        + "    }\n"
                        + "\n"
                        + "    static class Other {\n"
                        + "        String getName() {\n"
                        + "            return \"b\";\n"
                        + "        }\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void doesNotCollapseImports() {
        String source = Stream.of("Client", "ErrorCode", "EvaluationContext", "Hook", "Reason", "Value")
                .map(type -> "import dev.openfeature.%1$s." + type + ";\n")
                .collect(Collectors.joining("", "", "\nclass A {\n    %2$s\n}\n"));
        String fields = "Client a; ErrorCode b; EvaluationContext c; Hook<String> d; Reason e; Value f;";
        rewriteRun(java(String.format(source, "sdk", fields), String.format(source, "api", fields)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "import dev.openfeature.%1$s.ErrorCode;\n\n", "import dev.openfeature.%1$s.*;\n\n"})
    void keepsStaticImports(String otherImport) {
        String source = "import static dev.openfeature.%1$s.ErrorCode.*;\n"
                + "import static dev.openfeature.%1$s.Reason.STATIC;\n"
                + "import static dev.openfeature.%2$s.NoOpProvider.*;\n"
                + "import static java.util.Objects.*;\n"
                + "\n"
                + "%3$s"
                + "class A {\n"
                + "    Object a = requireNonNull(GENERAL) + PASSED_IN_DEFAULT;\n"
                + "    Object b = STATIC;\n"
                + "    %4$sErrorCode c;\n"
                + "}\n";
        String field = otherImport.isEmpty() ? "dev.openfeature.%1$s." : "";
        rewriteRun(java(
                String.format(source, "sdk", "sdk", String.format(otherImport, "sdk"), String.format(field, "sdk")),
                String.format(source, "api", "core", "import dev.openfeature.api.ErrorCode;\n\n", "")));
    }

    @Test
    void staticImportsGoWhereTheTypesGo() {
        TYPES.forEach((before, after) ->
                assertThat(MoveStaticImports.successor(before)).isEqualTo(after));
        assertThat(MoveStaticImports.successor("dev.openfeature.sdk.internal.ObjectUtils"))
                .isEqualTo("dev.openfeature.sdk.internal.ObjectUtils");
        assertThat(MoveStaticImports.successor("dev.openfeature.sdk.mine.Mine"))
                .isEqualTo("dev.openfeature.sdk.mine.Mine");
    }

    @Test
    void movesImplementationsToTheSdkAndLeavesPackagesOfOthers() {
        rewriteRun(
                java("package dev.openfeature.sdk.mine;\npublic class Mine {}\n"),
                java(
                        "import dev.openfeature.sdk.exceptions.ParseError;\n"
                                + "import dev.openfeature.sdk.mine.Mine;\n"
                                + "import dev.openfeature.sdk.providers.memory.InMemoryProvider;\n"
                                + "\n"
                                + "class A {\n"
                                + "    InMemoryProvider provider;\n"
                                + "    ParseError error;\n"
                                + "    Mine mine;\n"
                                + "}\n",
                        "import dev.openfeature.api.exceptions.ParseError;\n"
                                + "import dev.openfeature.core.providers.memory.InMemoryProvider;\n"
                                + "import dev.openfeature.sdk.mine.Mine;\n"
                                + "\n"
                                + "class A {\n"
                                + "    InMemoryProvider provider;\n"
                                + "    ParseError error;\n"
                                + "    Mine mine;\n"
                                + "}\n"));
    }

    private static Set<String> methodsOf(String type) {
        try {
            return Arrays.stream(Class.forName(type).getMethods())
                    .map(java.lang.reflect.Method::getName)
                    .collect(Collectors.toSet());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean isSuperType(String superType, String type) {
        try {
            return Class.forName(superType).isAssignableFrom(Class.forName(type));
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }
}
