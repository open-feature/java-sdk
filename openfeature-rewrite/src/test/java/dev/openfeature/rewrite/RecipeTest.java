package dev.openfeature.rewrite;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.config.Environment;
import org.openrewrite.config.YamlResourceLoader;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.style.ImportLayoutStyle;
import org.openrewrite.style.NamedStyles;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

/**
 * Runs the recipes for sources with the types of 1.x and 2.0. OpenRewrite's test support also checks that the types of
 * the result are known, and that a second run changes nothing.
 */
interface RecipeTest extends RewriteTest {

    String PACKAGE = "dev.openfeature.rewrite.";

    /** What OpenRewrite's plugins find out about sources formatted like the ones here: one block of imports. */
    NamedStyles STYLE = new NamedStyles(
            Tree.randomId(),
            "test",
            "test",
            "test",
            Set.of(),
            List.of(ImportLayoutStyle.builder()
                    .importStaticAllOthers()
                    .blankLine()
                    .importAllOthers()
                    .build()));

    @Override
    default void defaults(RecipeSpec spec) {
        spec.recipe(recipe("MigrateSourcesTo2_0")).parser(parser());
    }

    static JavaParser.Builder<?, ?> parser() {
        return JavaParser.fromJavaVersion()
                .classpath(Set.of(
                        location(dev.openfeature.sdk.Client.class),
                        location(dev.openfeature.api.Client.class),
                        location(dev.openfeature.core.NoOpProvider.class)))
                .styles(List.of(STYLE))
                .logCompilationWarningsAndErrors(true);
    }

    static Recipe recipe(String name) {
        return Environment.builder()
                .load(new YamlResourceLoader(
                        RecipeTest.class.getResourceAsStream("/META-INF/rewrite/openfeature-2.0.yml"),
                        Path.of("openfeature-2.0.yml").toUri(),
                        new java.util.Properties()))
                .scanRuntimeClasspath("org.openrewrite.java", "org.openrewrite.maven", "org.openrewrite.gradle")
                .build()
                .activateRecipes(List.of(PACKAGE + name));
    }

    /** The jar or the folder a class comes from. In the reactor it is a folder. */
    static Path location(Class<?> type) {
        try {
            return Path.of(
                    type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
