package dev.openfeature.sdk;

import static dev.openfeature.sdk.StringStructureContext.tokenForObjectMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StringStructureContextTest {
    private static final String KEY = "env";
    private final StringStructureContext east = new StringStructureContext(KEY, Map.of("host", "east"));

    @Test
    void inspectingStringsPreservesEqualityAndHashCode() {
        var first = new ImmutableStructure(Map.of("host", new Value("east")));
        var second = new ImmutableStructure(first.asMap());
        int originalHash = first.hashCode();

        assertTrue(first.containsOnlyStrings());
        assertEquals(second, first);
        assertEquals(originalHash, first.hashCode());
        assertEquals(second.hashCode(), first.hashCode());
    }

    @Test
    void snapshotsInputAndReturnsIndependentMutableMaps() {
        Map<String, String> original = new HashMap<>();
        original.put("host", "east");
        StringStructureContext context = new StringStructureContext(KEY, original);
        Object token = tokenForObjectMap(context, KEY);
        assertNotNull(token);

        original.put("host", "changed");
        Map<String, Object> first = context.asObjectMap();
        ((Map<?, ?>) first.get(KEY)).clear();
        first.clear();

        assertEquals(Map.of(KEY, Map.of("host", "east")), context.asObjectMap());
        assertSame(token, tokenForObjectMap(context, KEY));
        EvaluationContext copy = new ImmutableContext(context.asMap());
        assertEquals(copy, context);
        assertEquals(context, copy);
        assertEquals(copy.hashCode(), context.hashCode());
    }

    @Test
    void returnsTheTokenFromTheLastMatchingLayer() {
        EvaluationContext caller =
                new MutableContext().add(KEY, new ImmutableStructure(Map.of("host", new Value("caller"))));
        EvaluationContext invocation = new ImmutableContext("user", Map.of("organization", new Value("test")));
        EvaluationContext layers = new LayeredEvaluationContext(ImmutableContext.EMPTY, null, caller, invocation);
        StringStructureContext west = new StringStructureContext(KEY, Map.of("host", "west"));
        EvaluationContext first = layers.merge(east).merge(new StringStructureContext("other", Map.of()));

        Object eastToken = tokenForObjectMap(east, KEY);
        Object westToken = tokenForObjectMap(west, KEY);
        assertNotNull(eastToken);
        assertNotNull(westToken);
        assertNotSame(eastToken, westToken);
        assertSame(eastToken, tokenForObjectMap(first, KEY));
        assertSame(westToken, tokenForObjectMap(first.merge(west), KEY));
        assertEquals(Map.of("host", "west"), first.merge(west).asObjectMap().get(KEY));
        assertNull(tokenForObjectMap(east, "other"));
        assertNull(tokenForObjectMap(null, KEY));
    }

    @Test
    void nullAndOrdinaryOverridesRemoveTheToken() {
        EvaluationContext layers = new LayeredEvaluationContext(null, null, null, east);
        EvaluationContext nullOverride = layers.merge(new MutableContext(Collections.singletonMap(KEY, null)));
        assertEquals(Collections.singletonMap(KEY, null), nullOverride.asObjectMap());
        assertNull(tokenForObjectMap(nullOverride, KEY));

        EvaluationContext ordinaryOverride = layers.merge(new ImmutableContext(Map.of(KEY, new Value("scalar"))));
        assertEquals("scalar", ordinaryOverride.asObjectMap().get(KEY));
        assertNull(tokenForObjectMap(ordinaryOverride, KEY));
    }

    @Test
    void readsCurrentMutableLayerContentsOnEachLookup() {
        MutableContext mutable = new MutableContext().add("attribute", "initial");
        EvaluationContext layers = new LayeredEvaluationContext(null, null, east, mutable);
        Object token = tokenForObjectMap(east, KEY);
        assertSame(token, tokenForObjectMap(layers, KEY));

        mutable.add("attribute", List.of(new Value("item")));
        assertNull(tokenForObjectMap(layers, KEY));
        mutable.add("attribute", "restored");
        assertSame(token, tokenForObjectMap(layers, KEY));
        mutable.add(KEY, "replacement");
        assertNull(tokenForObjectMap(layers, KEY));
    }

    @Test
    void declinesOpaqueAndNestedLayersEvenWhenTheirKeysAreShadowed() {
        MutableContext opaque = new MutableContext() {
            @Override
            public Map<String, Object> asObjectMap() {
                return Map.of(KEY, "custom projection");
            }
        };
        EvaluationContext wrapped = new LayeredEvaluationContext(null, null, null, east);
        for (EvaluationContext layer : List.of(opaque, wrapped)) {
            assertNull(tokenForObjectMap(new LayeredEvaluationContext(layer, null, null, east), KEY));
            assertNull(tokenForObjectMap(new LayeredEvaluationContext(east, null, null, layer), KEY));
        }
        EvaluationContext overridden = new LayeredEvaluationContext(east, null, null, opaque);
        assertEquals("custom projection", overridden.asObjectMap().get(KEY));
    }

    @Test
    void declinesUnsupportedValuesInOtherAttributes() {
        for (Value unsupported : List.of(
                new Value(),
                new Value(7L),
                new Value("custom") {},
                new Value(List.of(new Value("item"))),
                new Value(new MutableStructure().add("host", "east")),
                new Value(new ImmutableStructure(Map.of("extra", new Value(7L)))))) {
            EvaluationContext mutable = new MutableContext(Map.of("other", unsupported));
            assertNull(tokenForObjectMap(new LayeredEvaluationContext(mutable, null, null, east), KEY));
        }
        EvaluationContext immutable = new ImmutableContext(Map.of("other", new Value(7L)));
        EvaluationContext layers = new LayeredEvaluationContext(immutable, null, null, east);
        assertNull(tokenForObjectMap(layers, KEY));
    }

    @Test
    void rejectsNullConstructorArgumentsAndNullStringEntries() {
        assertThrows(NullPointerException.class, () -> new StringStructureContext(null, Map.of()));
        assertThrows(NullPointerException.class, () -> new StringStructureContext(KEY, null));
        assertThrows(
                NullPointerException.class,
                () -> new StringStructureContext(KEY, Collections.singletonMap("host", null)));
        assertThrows(
                NullPointerException.class,
                () -> new StringStructureContext(KEY, Collections.singletonMap(null, "east")));
    }
}
