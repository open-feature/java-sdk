package dev.openfeature.rewrite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The examples in docs/migration-2.0.md: what the recipe makes of them, and that the result compiles. */
class ExamplesTest implements RecipeTest {

    private static final String GUIDE = "docs/migration-2.0.md";

    @TempDir
    Path classes;

    @ParameterizedTest
    @ValueSource(strings = {"Checkout", "TableProvider", "PrintHook", "RemoteProvider"})
    void recipeMigratesTheExample(String name) throws Exception {
        rewriteRun(java(read("before", name), read("after", name)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Checkout", "TableProvider", "PrintHook", "RemoteProvider"})
    void exampleCompilesBeforeWithTheSdkAndAfterWithTheApiAlone(String name) throws Exception {
        Path api = RecipeTest.location(dev.openfeature.api.Client.class);
        assertThat(compile(file("before", name), RecipeTest.location(dev.openfeature.sdk.Client.class), api))
                .isEmpty();
        assertThat(compile(file("after", name), api)).isEmpty();
    }

    /** The guide shows the changes as a diff, without the imports. */
    @ParameterizedTest
    @CsvSource({
        "before, after, Checkout",
        "before, after, TableProvider",
        "before, after, PrintHook",
        "before, after, RemoteProvider",
        "after, finished, RemoteProvider",
    })
    void guideShowsTheChanges(String from, String to, String name) throws Exception {
        List<String> before = code(from, name);
        List<String> after = code(to, name);
        Stream<String> removed =
                before.stream().filter(line -> !after.contains(line)).map(line -> "-" + line);
        Stream<String> added =
                after.stream().filter(line -> !before.contains(line)).map(line -> "+" + line);
        List<String> changes = Stream.concat(removed, added).collect(Collectors.toList());

        assertThat(diffs()).anySatisfy(diff -> {
            assertThat(diff.stream().filter(line -> !line.startsWith(" ")))
                    .containsExactlyInAnyOrderElementsOf(changes);
            assertThat(diff.stream().filter(line -> line.startsWith(" ")).map(line -> line.substring(1)))
                    .allMatch(line -> before.contains(line) && after.contains(line));
        });
    }

    @Test
    void theStepByHandCompiles() throws Exception {
        assertThat(compile(file("finished", "RemoteProvider"), RecipeTest.location(dev.openfeature.api.Client.class)))
                .isEmpty();
    }

    private static List<String> code(String version, String name) throws IOException, URISyntaxException {
        return read(version, name)
                .lines()
                .filter(line -> !line.isBlank() && !line.startsWith("import "))
                .collect(Collectors.toList());
    }

    private static List<List<String>> diffs() throws IOException {
        return Pattern.compile("```diff\n(.*?)```", Pattern.DOTALL)
                .matcher(guide())
                .results()
                .map(diff -> diff.group(1).lines().collect(Collectors.toList()))
                .collect(Collectors.toList());
    }

    private static String guide() throws IOException {
        Path folder = RecipeTest.location(ExamplesTest.class);
        while (!Files.exists(folder.resolve(GUIDE))) {
            folder = folder.getParent();
        }
        return Files.readString(folder.resolve(GUIDE));
    }

    private static Path file(String version, String name) throws URISyntaxException {
        return Path.of(ExamplesTest.class
                .getResource("/examples/" + version + "/" + name + ".java")
                .toURI());
    }

    private static String read(String version, String name) throws IOException, URISyntaxException {
        return Files.readString(file(version, name));
    }

    private String compile(Path source, Path... classpath) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        StringWriter errors = new StringWriter();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null)) {
            String path = String.join(
                    System.getProperty("path.separator"),
                    List.of(classpath).stream().map(Path::toString).toArray(String[]::new));
            compiler.getTask(
                            errors,
                            files,
                            null,
                            List.of("-proc:none", "-Xlint:-deprecation", "-classpath", path, "-d", classes.toString()),
                            null,
                            files.getJavaFileObjects(source))
                    .call();
        }
        return errors.toString().replaceAll("(?m)^Note: .*\\R?", "");
    }
}
