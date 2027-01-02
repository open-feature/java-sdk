package dev.openfeature.api;

import dev.openfeature.api.spi.OpenFeatureSdk;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The SDK found on the class path. A problem is kept and reported on every use, because an exception during class
 * initialization would show its message only to the first caller.
 */
final class InstalledSdk {
    static final String HINT = "Add the dependency dev.openfeature:openfeature-sdk.";

    private static final Logger log = LoggerFactory.getLogger(InstalledSdk.class);

    private static final InstalledSdk INSTANCE = find(InstalledSdk.class.getClassLoader());

    private final OpenFeatureSdk sdk;
    private final OpenFeatureAPI globalApi;
    private final String problem;
    private final Throwable cause;

    private InstalledSdk(OpenFeatureSdk sdk, OpenFeatureAPI globalApi) {
        this.sdk = sdk;
        this.globalApi = globalApi;
        this.problem = null;
        this.cause = null;
    }

    private InstalledSdk(String problem, Throwable cause) {
        this.sdk = null;
        this.globalApi = null;
        this.problem = problem;
        this.cause = cause;
    }

    static InstalledSdk get() {
        return INSTANCE;
    }

    static InstalledSdk find(ClassLoader classLoader) {
        List<OpenFeatureSdk> found = new ArrayList<>();
        try {
            ServiceLoader.load(OpenFeatureSdk.class, classLoader).forEach(found::add);
        } catch (ServiceConfigurationError e) {
            return new InstalledSdk("The OpenFeature SDK on the class path can't be loaded: " + e.getMessage(), e);
        }
        if (found.size() > 1) {
            String names =
                    found.stream().map(sdk -> sdk.getClass().getName()).sorted().collect(Collectors.joining(", "));
            return new InstalledSdk(
                    "More than one OpenFeature SDK is on the class path, keep only one of them: " + names, null);
        }
        if (found.isEmpty()) {
            log.warn("No OpenFeature SDK on the class path, all evaluations return their default value. {}", HINT);
            return new InstalledSdk(NoSdkApi::new, new NoSdkApi());
        }
        OpenFeatureSdk sdk = found.get(0);
        try {
            return new InstalledSdk(sdk, sdk.createApi());
        } catch (RuntimeException | LinkageError e) {
            return new InstalledSdk("The OpenFeature SDK " + sdk.getClass().getName() + " can't be started: " + e, e);
        }
    }

    OpenFeatureAPI globalApi() {
        failOnProblem();
        return globalApi;
    }

    OpenFeatureAPI createApi() {
        failOnProblem();
        return sdk.createApi();
    }

    private void failOnProblem() {
        if (problem != null) {
            throw new IllegalStateException(problem, cause);
        }
    }
}
