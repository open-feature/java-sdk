package dev.openfeature.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

class HookContextTest {
    @Specification(
            number = "4.2.2.2",
            text = "Condition: The client metadata field in the hook context MUST be immutable.")
    @Specification(
            number = "4.2.2.3",
            text = "Condition: The provider metadata field in the hook context MUST be immutable.")
    @Test
    void metadata_field_is_type_metadata() {
        ClientMetadata clientMetadata = mock(ClientMetadata.class);
        Metadata meta = mock(Metadata.class);
        HookContext<Object> hc = HookContext.builder()
                .flagKey("key")
                .type(FlagValueType.BOOLEAN)
                .clientMetadata(clientMetadata)
                .providerMetadata(meta)
                .ctx(new ImmutableContext())
                .defaultValue(false)
                .build();

        assertTrue(ClientMetadata.class.isAssignableFrom(hc.clientMetadata().getClass()));
        assertTrue(Metadata.class.isAssignableFrom(hc.providerMetadata().getClass()));
    }

    @Specification(
            number = "4.3.3.1",
            text =
                    "The before stage MUST run before flag resolution occurs. It accepts a hook context (required) and hook hints (optional) as parameters. It has no return value.")
    @Test
    void not_applicable_for_dynamic_context() {}

    @Test
    void equalsContextWithSameValuesOnly() {
        HookContext.Builder<String> builder = HookContext.<String>builder()
                .flagKey("key")
                .type(FlagValueType.STRING)
                .ctx(new ImmutableContext("user"))
                .defaultValue("default")
                .hookData(HookData.create());
        HookContext<String> context = builder.build();

        assertEquals(context, context);
        assertEquals(context, builder.build());
        assertEquals(context.hashCode(), builder.build().hashCode());
        assertEquals(context.toString(), builder.build().toString());
        assertNotEquals(context, builder.flagKey("other").build());
        assertNotEquals(context, mock(HookContext.class));
    }
}
