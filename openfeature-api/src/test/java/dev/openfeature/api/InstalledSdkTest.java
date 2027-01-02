package dev.openfeature.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import dev.openfeature.api.spi.OpenFeatureSdk;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstalledSdkTest {

    public static class OneSdk implements OpenFeatureSdk {
        @Override
        public OpenFeatureAPI createApi() {
            return mock(OpenFeatureAPI.class);
        }
    }

    public static class OtherSdk extends OneSdk {}

    public static class FailingSdk implements OpenFeatureSdk {
        @Override
        public OpenFeatureAPI createApi() {
            throw new IllegalArgumentException("wrong setting");
        }
    }

    @TempDir
    Path classPath;

    @Test
    @DisplayName("should use the only SDK on the class path")
    void usesSdk() throws IOException {
        InstalledSdk installed = findWith(OneSdk.class.getName());

        assertThat(installed.globalApi()).isNotInstanceOf(NoSdkApi.class).isSameAs(installed.globalApi());
        assertThat(installed.createApi()).isNotSameAs(installed.globalApi());
    }

    @Test
    @DisplayName("should name both SDKs if there are two, on every use")
    void failsWithTwoSdks() throws IOException {
        InstalledSdk installed = findWith(OneSdk.class.getName(), OtherSdk.class.getName());

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(installed::globalApi)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("More than one OpenFeature SDK")
                    .hasMessageContaining(OneSdk.class.getName())
                    .hasMessageContaining(OtherSdk.class.getName());
        }
        assertThatThrownBy(installed::createApi).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("should say which SDK can't be loaded")
    void failsWithBrokenSdk() throws IOException {
        InstalledSdk installed = findWith("com.example.MissingSdk");

        assertThatThrownBy(installed::globalApi)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("com.example.MissingSdk");
    }

    @Test
    @DisplayName("should say which SDK can't be started, on every use")
    void failsWithFailingSdk() throws IOException {
        InstalledSdk installed = findWith(FailingSdk.class.getName());

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(installed::globalApi)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(FailingSdk.class.getName())
                    .hasMessageContaining("wrong setting")
                    .hasCauseInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("should fall back to an API without function if there is no SDK")
    void fallsBackWithoutSdk() {
        // this module has no SDK on its class path
        assertThat(OpenFeatureAPI.getInstance())
                .isInstanceOf(NoSdkApi.class)
                .isSameAs(OpenFeatureAPI.getInstance())
                .isNotSameAs(OpenFeatureAPI.createIsolated());
    }

    private InstalledSdk findWith(String... sdks) throws IOException {
        Path services = Files.createDirectories(classPath.resolve("META-INF/services"));
        Files.write(
                services.resolve(OpenFeatureSdk.class.getName()),
                String.join("\n", sdks).getBytes());
        try (URLClassLoader classLoader = new URLClassLoader(
                new URL[] {classPath.toUri().toURL()}, getClass().getClassLoader())) {
            return InstalledSdk.find(classLoader);
        }
    }
}
