package com.chordcraft.android.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight pure-Java JSON parser and serializer with zero external dependencies.
 * Parses JSON objects into {@link LinkedHashMap}, arrays into {@link ArrayList},
 * strings into {@link String}, numbers into {@link Long} or {@link Double},
 * booleans into {@link Boolean}, and null into {@code null}.
 */
public final class SimpleJson {

    private SimpleJson() {
    }

    /**
     * Parses a JSON string into a Java value.
     *
     * @throws IllegalArgumentException if the input is malformed JSON
     */
    public static Object parse(String json) {
        if (json == null) {
            throw new IllegalArgumentException("JSON input is null");
        }
        Parser parser = new Parser(json);
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (parser.hasMore()) {
            throw new IllegalArgumentException("Unexpected trailing characters at position " + parser.pos);
        }
        return value;
    }

    /**
     * Parses a JSON object string into a {@code Map<String, Object>}.
     *
     * @throws IllegalArgumentException if the input is not a valid JSON object
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        Object parsed = parse(json);
        if (!(parsed instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
        return (Map<String, Object>) parsed;
    }

    /**
     * Safely parses a JSON object string, returning {@code null} on invalid input.
     */
    public static Map<String, Object> tryParseObject(String json) {
        try {
            return parseObject(json);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Serializes a Java value into compact JSON.
     */
    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder();
        writeJson(value, sb, false, 0);
        return sb.toString();
    }

    /**
     * Serializes a Java value into pretty-printed JSON with 2-space indentation.
     */
    public static String stringifyPretty(Object value) {
        StringBuilder sb = new StringBuilder();
        writeJson(value, sb, true, 0);
        return sb.toString();
    }

    // ---- Typed Access Helpers ----

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?>) {
            return (Map<String, Object>) value;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object value) {
        if (value instanceof List<?>) {
            return (List<Object>) value;
        }
        return null;
    }

    public static String getString(Map<String, Object> map, String key, String fallback) {
        if (map == null || !map.containsKey(key)) {
            return fallback;
        }
        Object val = map.get(key);
        return val instanceof String ? (String) val : fallback;
    }

    public static int getInt(Map<String, Object> map, String key, int fallback) {
        if (map == null || !map.containsKey(key)) {
            return fallback;
        }
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        if (val instanceof String) {
            try {
                return Integer.parseInt(((String) val).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public static Integer getOptionalInt(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key)) {
            return null;
        }
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        if (val instanceof String) {
            try {
                return Integer.parseInt(((String) val).trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static double getDouble(Map<String, Object> map, String key, double fallback) {
        if (map == null || !map.containsKey(key)) {
            return fallback;
        }
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).doubleValue();
        }
        if (val instanceof String) {
            try {
                return Double.parseDouble(((String) val).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public static Double getOptionalDouble(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key)) {
            return null;
        }
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).doubleValue();
        }
        if (val instanceof String) {
            try {
                return Double.parseDouble(((String) val).trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static boolean getBoolean(Map<String, Object> map, String key, boolean fallback) {
        if (map == null || !map.containsKey(key)) {
            return fallback;
        }
        Object val = map.get(key);
        return val instanceof Boolean ? (Boolean) val : fallback;
    }

    public static Boolean getOptionalBoolean(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key)) {
            return null;
        }
        Object val = map.get(key);
        return val instanceof Boolean ? (Boolean) val : null;
    }

    public static List<String> getStringList(Map<String, Object> map, String key) {
        List<String> out = new ArrayList<>();
        if (map == null) {
            return out;
        }
        List<Object> raw = asList(map.get(key));
        if (raw == null) {
            return out;
        }
        for (Object item : raw) {
            if (item instanceof String) {
                out.add((String) item);
            }
        }
        return out;
    }

    public static List<Integer> getIntList(Map<String, Object> map, String key) {
        List<Integer> out = new ArrayList<>();
        if (map == null) {
            return out;
        }
        List<Object> raw = asList(map.get(key));
        if (raw == null) {
            return out;
        }
        for (Object item : raw) {
            if (item instanceof Number) {
                out.add(((Number) item).intValue());
            }
        }
        return out;
    }

    // ---- Serializer ----

    private static void writeJson(Object value, StringBuilder sb, boolean pretty, int depth) {
        if (value == null) {
            sb.append("null");
            return;
        }
        if (value instanceof Boolean) {
            sb.append((Boolean) value ? "true" : "false");
            return;
        }
        if (value instanceof Number) {
            if (value instanceof Double) {
                double d = (Double) value;
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    sb.append("null");
                } else if (d == Math.rint(d) && !Double.toString(d).contains("E")) {
                    sb.append((long) d);
                } else {
                    sb.append(d);
                }
            } else if (value instanceof Float) {
                float f = (Float) value;
                if (Float.isNaN(f) || Float.isInfinite(f)) {
                    sb.append("null");
                } else {
                    sb.append(f);
                }
            } else {
                sb.append(value);
            }
            return;
        }
        if (value instanceof String) {
            writeString((String) value, sb);
            return;
        }
        if (value instanceof Map<?, ?>) {
            Map<?, ?> map = (Map<?, ?>) value;
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                if (pretty) {
                    sb.append('\n');
                    appendIndent(sb, depth + 1);
                }
                writeString(String.valueOf(entry.getKey()), sb);
                sb.append(pretty ? ": " : ":");
                writeJson(entry.getValue(), sb, pretty, depth + 1);
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, depth);
            }
            sb.append('}');
            return;
        }
        if (value instanceof Iterable<?>) {
            Iterable<?> list = (Iterable<?>) value;
            List<Object> items = new ArrayList<>();
            for (Object o : list) {
                items.add(o);
            }
            writeArray(items, sb, pretty, depth);
            return;
        }
        if (value instanceof int[]) {
            int[] arr = (int[]) value;
            List<Object> items = new ArrayList<>(arr.length);
            for (int v : arr) {
                items.add(v);
            }
            writeArray(items, sb, pretty, depth);
            return;
        }
        if (value instanceof Object[]) {
            Object[] arr = (Object[]) value;
            List<Object> items = new ArrayList<>(arr.length);
            for (Object v : arr) {
                items.add(v);
            }
            writeArray(items, sb, pretty, depth);
            return;
        }
        writeString(String.valueOf(value), sb);
    }

    private static void writeArray(List<Object> items, StringBuilder sb, boolean pretty, int depth) {
        if (items.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append('[');
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, depth + 1);
            }
            writeJson(items.get(i), sb, pretty, depth + 1);
        }
        if (pretty) {
            sb.append('\n');
            appendIndent(sb, depth);
        }
        sb.append(']');
    }

    private static void appendIndent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
    }

    private static void writeString(String str, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < str.length(); i++) {
            char ch = str.charAt(i);
            switch (ch) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    // ---- Recursive-Descent Parser ----

    private static final class Parser {
        final String src;
        final int len;
        int pos;

        Parser(String src) {
            this.src = src;
            this.len = src.length();
            this.pos = 0;
        }

        boolean hasMore() {
            return pos < len;
        }

        void skipWhitespace() {
            while (pos < len) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= len) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = src.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    return parseLiteral("true", Boolean.TRUE);
                case 'f':
                    return parseLiteral("false", Boolean.FALSE);
                case 'n':
                    return parseLiteral("null", null);
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw new IllegalArgumentException("Unexpected char '" + c + "' at position " + pos);
            }
        }

        Map<String, Object> parseObject() {
            pos++; // consume '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (pos < len && src.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (pos >= len || src.charAt(pos) != '"') {
                    throw new IllegalArgumentException("Expected string key at position " + pos);
                }
                String key = parseString();
                skipWhitespace();
                if (pos >= len || src.charAt(pos) != ':') {
                    throw new IllegalArgumentException("Expected ':' after key at position " + pos);
                }
                pos++;
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (pos >= len) {
                    throw new IllegalArgumentException("Unterminated JSON object");
                }
                char next = src.charAt(pos);
                if (next == '}') {
                    pos++;
                    return map;
                }
                if (next != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at position " + pos);
                }
                pos++;
            }
        }

        List<Object> parseArray() {
            pos++; // consume '['
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (pos < len && src.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (pos >= len) {
                    throw new IllegalArgumentException("Unterminated JSON array");
                }
                char next = src.charAt(pos);
                if (next == ']') {
                    pos++;
                    return list;
                }
                if (next != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at position " + pos);
                }
                pos++;
            }
        }

        String parseString() {
            pos++; // consume '"'
            StringBuilder sb = new StringBuilder();
            while (pos < len) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= len) {
                        throw new IllegalArgumentException("Unterminated escape sequence");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > len) {
                                throw new IllegalArgumentException("Invalid unicode escape at position " + pos);
                            }
                            String hex = src.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new IllegalArgumentException("Invalid unicode escape \\u" + hex);
                            }
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape '\\" + esc + "'");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string literal");
        }

        Object parseLiteral(String expected, Object result) {
            if (src.startsWith(expected, pos)) {
                pos += expected.length();
                return result;
            }
            throw new IllegalArgumentException("Invalid literal at position " + pos);
        }

        Number parseNumber() {
            int start = pos;
            boolean isFloat = false;
            if (src.charAt(pos) == '-') {
                pos++;
            }
            if (pos >= len || !Character.isDigit(src.charAt(pos))) {
                throw new IllegalArgumentException("Invalid number at position " + start);
            }
            while (pos < len && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            if (pos < len && src.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                if (pos >= len || !Character.isDigit(src.charAt(pos))) {
                    throw new IllegalArgumentException("Invalid fraction in number at position " + pos);
                }
                while (pos < len && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < len && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < len && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                if (pos >= len || !Character.isDigit(src.charAt(pos))) {
                    throw new IllegalArgumentException("Invalid exponent in number at position " + pos);
                }
                while (pos < len && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = src.substring(start, pos);
            try {
                if (isFloat) {
                    return Double.parseDouble(numStr);
                }
                long val = Long.parseLong(numStr);
                if (val >= Integer.MIN_VALUE && val <= Integer.MAX_VALUE) {
                    return (int) val;
                }
                return val;
            } catch (NumberFormatException e) {
                return Double.parseDouble(numStr);
            }
        }
    }
}
