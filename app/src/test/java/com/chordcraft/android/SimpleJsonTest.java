package com.chordcraft.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.chordcraft.android.api.SimpleJson;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Regression tests for the dependency-free JSON parser/serializer used by the LLM + MCP layer. */
public class SimpleJsonTest {

    @Test
    public void parsesObjectWithNestedValues() {
        Map<String, Object> parsed = SimpleJson.tryParseObject(
                "{\"name\":\"Am\",\"fret\":5,\"ratio\":1.5,\"flag\":true,\"none\":null,"
                        + "\"list\":[1,2,3],\"nested\":{\"k\":\"v\"}}");
        assertTrue(parsed != null);
        assertEquals("Am", SimpleJson.getString(parsed, "name", ""));
        assertEquals(5, SimpleJson.getInt(parsed, "fret", 0));
        assertTrue(SimpleJson.getBoolean(parsed, "flag", false));
        assertNull(parsed.get("none"));
        List<Object> list = SimpleJson.asList(parsed.get("list"));
        assertTrue(list != null);
        assertEquals(3, list.size());
        Map<String, Object> nested = SimpleJson.asMap(parsed.get("nested"));
        assertTrue(nested != null);
        assertEquals("v", SimpleJson.getString(nested, "k", ""));
    }

    @Test
    public void handlesEscapesAndUnicode() {
        Map<String, Object> parsed = SimpleJson.tryParseObject(
                "{\"s\":\"line\\nquote\\\"slash\\\\tab\\tuni\\u4E2D\"}");
        assertTrue(parsed != null);
        assertEquals("line\nquote\"slash\\tab\tuni\u4E2D", parsed.get("s"));
    }

    @Test
    public void rejectsMalformedInput() {
        assertNull(SimpleJson.tryParseObject("{"));
        assertNull(SimpleJson.tryParseObject("not json"));
        assertNull(SimpleJson.tryParseObject("[1,2]"));
        try {
            SimpleJson.parse("{\"a\":}");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void stringifiesBackToValidJson() {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("tool", "tuxguitar_write_measures");
        node.put("count", 2);
        node.put("items", Arrays.asList("a", "b\"c"));
        String json = SimpleJson.stringify(node);
        Map<String, Object> reparsed = SimpleJson.tryParseObject(json);
        assertTrue(reparsed != null);
        assertEquals("tuxguitar_write_measures", reparsed.get("tool"));
        assertEquals(2, SimpleJson.getInt(reparsed, "count", -1));
        assertFalse(json.contains("null"));
    }

    @Test
    public void readsStringLists() {
        Map<String, Object> args = SimpleJson.tryParseObject("{\"progression\":[\"Am\",\"F\",\"C\"]}");
        assertTrue(args != null);
        List<String> chords = SimpleJson.getStringList(args, "progression");
        assertEquals(Arrays.asList("Am", "F", "C"), chords);
        assertTrue(SimpleJson.getStringList(args, "missing").isEmpty());
    }
}
