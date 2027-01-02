package dev.openfeature.rewrite;

import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcTestJava;
import static org.openrewrite.maven.Assertions.pomXml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.gradle.marker.GradleProject;
import org.openrewrite.maven.MavenExecutionContextView;
import org.openrewrite.maven.tree.MavenRepository;
import org.openrewrite.test.RecipeSpec;

/** Runs without network: the artifacts are in a repository the test makes. */
class BuildFilesTest implements RecipeTest {

    @TempDir
    static Path repository;

    private String version;

    @BeforeEach
    void publish() throws IOException {
        Properties properties = new Properties();
        try (InputStream file = getClass().getResourceAsStream("/version.properties")) {
            properties.load(file);
        }
        version = properties.getProperty("version");
        publish("sdk", "1.23.0");
        publish("openfeature-api", version);
        publish("openfeature-sdk", version);
    }

    private static void publish(String artifact, String version) throws IOException {
        Path folder = Files.createDirectories(repository.resolve("dev/openfeature/" + artifact + "/" + version));
        Files.writeString(
                folder.resolve(artifact + "-" + version + ".pom"),
                "<project><modelVersion>4.0.0</modelVersion>" + coordinates(artifact, version) + "</project>");
        Files.writeString(folder.resolve(artifact + "-" + version + ".jar"), "not empty");
    }

    private static String coordinates(String artifact, String version) {
        return "<groupId>dev.openfeature</groupId><artifactId>" + artifact + "</artifactId><version>" + version
                + "</version>";
    }

    @Override
    public void defaults(RecipeSpec spec) {
        MavenExecutionContextView context = MavenExecutionContextView.view(new InMemoryExecutionContext(error -> {
            throw new AssertionError(error);
        }));
        context.setAddCentralRepository(false);
        context.setAddLocalRepository(false);
        context.setRepositories(List.of(repository()));
        spec.parser(RecipeTest.parser()).executionContext(context);
    }

    private static MavenRepository repository() {
        return MavenRepository.builder()
                .id("test")
                .uri(repository.toUri().toString())
                .releases(true)
                .snapshots(true)
                .knownToExist(true)
                .build();
    }

    @Test
    void applicationsGetTheSdk() {
        rewriteRun(
                spec -> spec.recipe(RecipeTest.recipe("MigrateTo2_0")),
                pomXml(pom(dependency("sdk", "1.23.0", "")), pom(dependency("openfeature-sdk", version, ""))));
    }

    @Test
    void librariesGetTheApiAndTheSdkForTests() {
        rewriteRun(
                spec -> spec.recipe(RecipeTest.recipe("MigrateLibraryTo2_0")),
                mavenProject(
                        "library",
                        pomXml(
                                pom(dependency("sdk", "1.23.0", "provided")),
                                pom(dependency("openfeature-api", version, "provided")
                                        + dependency("openfeature-sdk", version, "test"))),
                        srcTestJava(
                                java(
                                        "import dev.openfeature.sdk.OpenFeatureAPI;\n\nclass A {\n    OpenFeatureAPI api;\n}\n",
                                        "import dev.openfeature.api.OpenFeatureAPI;\n\nclass A {\n    OpenFeatureAPI api;\n}\n"))));
    }

    @Test
    void gradleDependenciesChangeToo() {
        String build = "plugins {\n    id 'java-library'\n}\n\ndependencies {\n    %s\n}\n";
        rewriteRun(
                spec -> spec.recipe(RecipeTest.recipe("MigrateTo2_0")),
                buildGradle(
                        String.format(build, "implementation 'dev.openfeature:sdk:1.23.0'"),
                        String.format(build, "implementation 'dev.openfeature:openfeature-sdk:" + version + "'"),
                        // OpenRewrite's Gradle plugin adds this, and the recipe does nothing without it
                        gradle -> gradle.markers(GradleProject.builder()
                                .mavenRepositories(List.of(repository()))
                                .build())));
    }

    private static String pom(String dependencies) {
        return "<project>\n"
                + "    <modelVersion>4.0.0</modelVersion>\n"
                + "    <groupId>org.example</groupId>\n"
                + "    <artifactId>example</artifactId>\n"
                + "    <version>1</version>\n"
                + "    <dependencies>\n"
                + dependencies
                + "    </dependencies>\n"
                + "</project>\n";
    }

    private static String dependency(String artifact, String version, String scope) {
        return "        <dependency>\n"
                + "            <groupId>dev.openfeature</groupId>\n"
                + "            <artifactId>" + artifact + "</artifactId>\n"
                + "            <version>" + version + "</version>\n"
                + (scope.isEmpty() ? "" : "            <scope>" + scope + "</scope>\n")
                + "        </dependency>\n";
    }
}
