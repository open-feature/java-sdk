package dev.openfeature.sdk.compat;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.api.Client;
import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.OpenFeatureAPI;
import dev.openfeature.contrib.hooks.otel.TracesHook;
import dev.openfeature.contrib.providers.envvar.EnvVarProvider;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.testing.junit5.OpenTelemetryExtension;
import io.opentelemetry.sdk.trace.data.EventData;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * Jars as they are on Maven Central, compiled against sdk 1.x.
 */
class ReleasedArtifactsSingeltonTest {

    @RegisterExtension
    static final OpenTelemetryExtension OTEL = OpenTelemetryExtension.create();

    private final dev.openfeature.sdk.OpenFeatureAPI legacyApi = dev.openfeature.sdk.OpenFeatureAPI.getInstance();
    private final OpenFeatureAPI api = OpenFeatureAPI.getInstance();
    private final Client client = api.getClient();

    @BeforeEach
    void setUp() {
        Map<String, String> environment =
                Map.of("BOOLEAN", "true", "STRING", "value", "INTEGER", "42", "DOUBLE", "0.5");
        legacyApi.setProviderAndWait(new EnvVarProvider(environment::get));
    }

    @AfterEach
    void reset() {
        api.shutdown();
    }

    @Test
    void envVarProvider() {
        assertThat(client.getBooleanValue("BOOLEAN", false)).isTrue();
        assertThat(client.getStringValue("STRING", "default")).isEqualTo("value");
        assertThat(client.getIntegerValue("INTEGER", 1)).isEqualTo(42);
        assertThat(client.getLongValue("INTEGER", 1L)).isEqualTo(42L);
        assertThat(client.getDoubleValue("DOUBLE", 1.0)).isEqualTo(0.5);
        assertThat(client.getStringDetails("MISSING", "default").errorCode()).isEqualTo(ErrorCode.FLAG_NOT_FOUND);
        assertThat(client.getIntegerDetails("STRING", 1).errorCode()).isEqualTo(ErrorCode.PARSE_ERROR);

        assertThat(legacyApi.getClient().getStringValue("STRING", "default")).isEqualTo("value");
    }

    @Test
    void openTelemetryHook() {
        legacyApi.addHooks(new TracesHook());
        Span span =
                OTEL.getOpenTelemetry().getTracer("test").spanBuilder("request").startSpan();
        try (Scope ignored = span.makeCurrent()) {
            client.getStringValue("STRING", "default");
            client.getStringValue("MISSING", "default");
        } finally {
            span.end();
        }

        assertThat(OTEL.getSpans()).hasSize(1);
        assertThat(OTEL.getSpans().get(0).getEvents())
                .extracting(EventData::getName)
                .containsExactly("feature_flag", "exception");
        assertThat(OTEL.getSpans().get(0).getEvents().get(0).getAttributes().asMap())
                .containsEntry(AttributeKey.stringKey("feature_flag.key"), "STRING")
                .containsEntry(AttributeKey.stringKey("feature_flag.provider_name"), "Environment Variables Provider");
        assertThat(OTEL.getSpans()
                        .get(0)
                        .getEvents()
                        .get(1)
                        .getAttributes()
                        .get(AttributeKey.stringKey("exception.type")))
                .isEqualTo("dev.openfeature.sdk.exceptions.FlagNotFoundError");
    }
}
