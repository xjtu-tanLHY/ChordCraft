package com.chordcraft.android.api;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * OpenAI-compatible Chat Completions client &amp; multi-round Function Calling loop
 * via {@link HttpURLConnection}. Supports presets (DeepSeek, OpenAI, OpenRouter, Ollama),
 * connection testing, cancellation, and a decoupled config persistence hook.
 */
public class LlmClientService {

    public static final String DEFAULT_COMPOSITION_SYSTEM_PROMPT =
            "You are TuxGuitar AI Composer, an expert guitar and music composition assistant inside ChordCraft. "
            + "Use the provided tools to inspect the current score, look up chord voicings, create or edit tracks, "
            + "write measures, compose riffs/solos, add chord progressions with strumming or fingerstyle patterns, "
            + "set tempo/time signature/markers, and transpose parts. Always inspect the score or chord info when needed, "
            + "and include clean explanations of what you composed.";

    public static final class LlmProviderPreset {
        public final String id;
        public final String label;
        public final String baseUrl;
        public final String defaultModel;
        public final boolean requiresApiKey;

        public LlmProviderPreset(
                String id,
                String label,
                String baseUrl,
                String defaultModel,
                boolean requiresApiKey
        ) {
            this.id = id;
            this.label = label;
            this.baseUrl = baseUrl;
            this.defaultModel = defaultModel;
            this.requiresApiKey = requiresApiKey;
        }
    }

    public static final List<LlmProviderPreset> LLM_PROVIDER_PRESETS = Collections.unmodifiableList(Arrays.asList(
            new LlmProviderPreset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", true),
            new LlmProviderPreset("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", true),
            new LlmProviderPreset("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "anthropic/claude-3.5-sonnet", true),
            new LlmProviderPreset("ollama", "Ollama / Local", "http://127.0.0.1:11434/v1", "qwen2.5:14b", false)
    ));

    public static final class LlmConfig {
        public String presetId = "deepseek";
        public String baseUrl = "https://api.deepseek.com/v1";
        public String apiKey = "";
        public String model = "deepseek-chat";
        public double temperature = 0.4;
        public int maxTokens = 2048;
        public int maxToolRounds = 8;
        public String systemPrompt = DEFAULT_COMPOSITION_SYSTEM_PROMPT;
        public boolean localServerEnabled = false;
        public int localServerPort = 18866;
        public String localServerToken = "";

        public LlmConfig cloneConfig() {
            LlmConfig c = new LlmConfig();
            c.presetId = presetId;
            c.baseUrl = baseUrl;
            c.apiKey = apiKey;
            c.model = model;
            c.temperature = temperature;
            c.maxTokens = maxTokens;
            c.maxToolRounds = maxToolRounds;
            c.systemPrompt = systemPrompt;
            c.localServerEnabled = localServerEnabled;
            c.localServerPort = localServerPort;
            c.localServerToken = localServerToken;
            return c;
        }
    }

    public static final class LlmToolCall {
        public final String id;
        public final String name;
        public final String arguments;

        public LlmToolCall(String id, String name, String arguments) {
            this.id = id;
            this.name = name;
            this.arguments = arguments != null ? arguments : "{}";
        }
    }

    public static final class LlmChatMessage {
        public final String id;
        public final String role;
        public final String content;
        public final List<LlmToolCall> toolCalls;
        public final String toolCallId;
        public final String toolName;
        public final String tabPreview;
        public final boolean isError;
        public final long timestamp;

        public LlmChatMessage(
                String id,
                String role,
                String content,
                List<LlmToolCall> toolCalls,
                String toolCallId,
                String toolName,
                String tabPreview,
                boolean isError
        ) {
            this.id = id;
            this.role = role;
            this.content = content != null ? content : "";
            this.toolCalls = toolCalls != null ? Collections.unmodifiableList(new ArrayList<>(toolCalls)) : null;
            this.toolCallId = toolCallId;
            this.toolName = toolName;
            this.tabPreview = tabPreview;
            this.isError = isError;
            this.timestamp = System.currentTimeMillis();
        }
    }

    public interface LlmAgentCallbacks {
        default void onMessageAdded(LlmChatMessage message) {}
        default void onToolExecuted(ScoreCompositionTools.ToolExecutionResult result) {}
        default void onRoundChanged(int round, int maxRounds) {}
        default void onStatusChange(String status) {}
    }

    /**
     * Decoupled persistence hook (e.g. backed by Android SharedPreferences).
     */
    public interface ConfigPersistenceHook {
        LlmConfig load();
        void save(LlmConfig config);
    }

    public static final class ConnectionTestResult {
        public final boolean ok;
        public final int statusCode;
        public final String message;

        public ConnectionTestResult(boolean ok, int statusCode, String message) {
            this.ok = ok;
            this.statusCode = statusCode;
            this.message = message;
        }
    }

    /**
     * Transport abstraction allowing deterministic unit testing without live HTTP.
     */
    public interface HttpTransport {
        HttpResponseData execute(String method, String url, Map<String, String> headers, String body) throws IOException;
    }

    public static final class HttpResponseData {
        public final int statusCode;
        public final String body;

        public HttpResponseData(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body != null ? body : "";
        }
    }

    private static final class ParsedChoiceResult {
        String content = "";
        final List<LlmToolCall> toolCalls = new ArrayList<>();
        String errorMessage;
    }

    private final ScoreCompositionTools scoreTools;
    private LlmConfig config = new LlmConfig();
    private final List<LlmChatMessage> history = new ArrayList<>();
    private final AtomicLong msgCounter = new AtomicLong(0);
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private ConfigPersistenceHook persistenceHook;
    private HttpTransport httpTransport;
    private volatile HttpURLConnection activeConnection;

    public LlmClientService(ScoreCompositionTools scoreTools) {
        this(scoreTools, null);
    }

    public LlmClientService(ScoreCompositionTools scoreTools, LlmConfig initialConfig) {
        if (scoreTools == null) {
            throw new IllegalArgumentException("ScoreCompositionTools must not be null");
        }
        this.scoreTools = scoreTools;
        if (initialConfig != null) {
            this.config = initialConfig.cloneConfig();
        }
        this.httpTransport = this::defaultHttpExecute;
    }

    public void setHttpTransport(HttpTransport transport) {
        this.httpTransport = transport != null ? transport : this::defaultHttpExecute;
    }

    public void setPersistenceHook(ConfigPersistenceHook hook) {
        this.persistenceHook = hook;
    }

    public void loadPersistedConfig() {
        if (persistenceHook != null) {
            LlmConfig loaded = persistenceHook.load();
            if (loaded != null) {
                this.config = loaded.cloneConfig();
            }
        }
    }

    public void saveConfig() {
        if (persistenceHook != null) {
            persistenceHook.save(config.cloneConfig());
        }
    }

    public LlmConfig getConfig() {
        return config.cloneConfig();
    }

    public void setConfig(LlmConfig nextConfig) {
        if (nextConfig != null) {
            this.config = nextConfig.cloneConfig();
        }
    }

    public boolean isBusy() {
        return busy.get();
    }

    public void cancel() {
        cancelled.set(true);
        HttpURLConnection conn = activeConnection;
        if (conn != null) {
            try {
                conn.disconnect();
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized List<LlmChatMessage> getHistory() {
        return new ArrayList<>(history);
    }

    public synchronized void clearHistory() {
        history.clear();
    }

    public synchronized void addMessage(LlmChatMessage message) {
        if (message != null) {
            history.add(message);
        }
    }

    public LlmProviderPreset applyPreset(String presetId, boolean preserveApiKey) {
        for (LlmProviderPreset preset : LLM_PROVIDER_PRESETS) {
            if (preset.id.equals(presetId)) {
                config.presetId = preset.id;
                config.baseUrl = preset.baseUrl;
                config.model = preset.defaultModel;
                if (!preserveApiKey) {
                    config.apiKey = "";
                }
                return preset;
            }
        }
        return null;
    }

    public ConnectionTestResult testConnection() {
        String endpoint = buildEndpointUrl("/models");
        try {
            HttpResponseData resp = httpTransport.execute("GET", endpoint, buildAuthHeaders(), null);
            boolean ok = resp.statusCode >= 200 && resp.statusCode < 300;
            String msg = ok ? "Connected (" + resp.statusCode + ")" : "HTTP " + resp.statusCode;
            return new ConnectionTestResult(ok, resp.statusCode, msg);
        } catch (IOException e) {
            return new ConnectionTestResult(false, 0, e.getMessage() != null ? e.getMessage() : "Network error");
        }
    }

    public LlmChatMessage sendUserMessage(String userText, LlmAgentCallbacks callbacks) {
        String trimmed = userText != null ? userText.trim() : "";
        if (trimmed.isEmpty()) {
            return pushMessage("assistant", "Please enter a composition request.", callbacks,
                    null, null, null, null, true);
        }
        if (!busy.compareAndSet(false, true)) {
            return pushMessage("assistant", "Assistant is already processing a request.", callbacks,
                    null, null, null, null, true);
        }

        try {
            LlmProviderPreset preset = findPreset(config.presetId);
            boolean requiresKey = preset != null
                    ? preset.requiresApiKey
                    : (!config.baseUrl.contains("127.0.0.1") && !config.baseUrl.contains("localhost"));
            if (requiresKey && (config.apiKey == null || config.apiKey.trim().isEmpty())) {
                return pushMessage(
                        "assistant",
                        "API Key is not configured. Open AI Settings to enter your API key or switch to Ollama/Local.",
                        callbacks, null, null, null, null, true
                );
            }

            cancelled.set(false);
            pushMessage("user", trimmed, callbacks, null, null, null, null, false);

            int maxRounds = Math.max(1, config.maxToolRounds);
            String lastTabPreview = null;

            for (int round = 1; round <= maxRounds; round++) {
                if (cancelled.get()) {
                    return pushMessage("assistant", "Request cancelled.", callbacks,
                            null, null, null, lastTabPreview, false);
                }
                if (callbacks != null) {
                    callbacks.onRoundChanged(round, maxRounds);
                    callbacks.onStatusChange("Thinking (round " + round + "/" + maxRounds + ")...");
                }

                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("model", config.model);
                payload.put("messages", buildWireMessages());
                payload.put("tools", scoreTools.getOpenAiToolDefinitions());
                payload.put("tool_choice", "auto");
                payload.put("temperature", config.temperature);
                payload.put("max_tokens", config.maxTokens);

                ParsedChoiceResult parsed = postChatCompletions(payload);
                if (parsed.errorMessage != null) {
                    return pushMessage("assistant", parsed.errorMessage, callbacks,
                            null, null, null, lastTabPreview, true);
                }

                if (parsed.toolCalls.isEmpty()) {
                    String finalText = !parsed.content.isEmpty() ? parsed.content : "Score updated.";
                    return pushMessage("assistant", finalText, callbacks,
                            null, null, null, lastTabPreview, false);
                }

                pushMessage("assistant", parsed.content, callbacks, parsed.toolCalls, null, null, null, false);

                for (LlmToolCall tc : parsed.toolCalls) {
                    if (cancelled.get()) {
                        return pushMessage("assistant", "Tool loop cancelled.", callbacks,
                                null, null, null, lastTabPreview, false);
                    }
                    if (callbacks != null) {
                        callbacks.onStatusChange("Running " + tc.name + "...");
                    }
                    ScoreCompositionTools.ToolExecutionResult execRes = scoreTools.executeTool(tc.name, tc.arguments);
                    if (execRes.tabPreview != null && !execRes.tabPreview.isEmpty()) {
                        lastTabPreview = execRes.tabPreview;
                    }
                    if (callbacks != null) {
                        callbacks.onToolExecuted(execRes);
                    }
                    pushMessage(
                            "tool",
                            execRes.content,
                            callbacks,
                            null,
                            tc.id,
                            tc.name,
                            execRes.tabPreview,
                            !execRes.ok
                    );
                }
            }

            return pushMessage(
                    "assistant",
                    "Reached max tool rounds (" + maxRounds + "). Review the updated score above.",
                    callbacks, null, null, null, lastTabPreview, false
            );
        } finally {
            busy.set(false);
            if (callbacks != null) {
                callbacks.onStatusChange("Idle");
            }
        }
    }

    private LlmChatMessage pushMessage(
            String role,
            String content,
            LlmAgentCallbacks callbacks,
            List<LlmToolCall> toolCalls,
            String toolCallId,
            String toolName,
            String tabPreview,
            boolean isError
    ) {
        long seq = msgCounter.incrementAndGet();
        LlmChatMessage msg = new LlmChatMessage(
                "msg_" + System.currentTimeMillis() + "_" + seq,
                role,
                content,
                toolCalls,
                toolCallId,
                toolName,
                tabPreview,
                isError
        );
        synchronized (this) {
            history.add(msg);
        }
        if (callbacks != null) {
            callbacks.onMessageAdded(msg);
        }
        return msg;
    }

    private LlmProviderPreset findPreset(String id) {
        for (LlmProviderPreset p : LLM_PROVIDER_PRESETS) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    private String buildEndpointUrl(String suffix) {
        String base = config.baseUrl != null ? config.baseUrl.trim() : "";
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + suffix;
    }

    private Map<String, String> buildAuthHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
        String key = config.apiKey != null ? config.apiKey.trim() : "";
        if (!key.isEmpty()) {
            headers.put("Authorization", "Bearer " + key);
        }
        return headers;
    }

    private List<Map<String, Object>> buildWireMessages() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sysPrompt = (config.systemPrompt != null && !config.systemPrompt.trim().isEmpty())
                ? config.systemPrompt
                : DEFAULT_COMPOSITION_SYSTEM_PROMPT;

        Map<String, Object> sysMsg = new LinkedHashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", sysPrompt);
        list.add(sysMsg);

        List<LlmChatMessage> snapshot = getHistory();
        for (LlmChatMessage m : snapshot) {
            if ("system".equals(m.role)) {
                continue;
            }
            Map<String, Object> wm = new LinkedHashMap<>();
            wm.put("role", m.role);
            wm.put("content", !m.content.isEmpty() ? m.content : (m.toolCalls != null ? null : ""));
            if (m.toolCalls != null && !m.toolCalls.isEmpty()) {
                List<Map<String, Object>> wtcs = new ArrayList<>();
                for (LlmToolCall tc : m.toolCalls) {
                    Map<String, Object> fn = new LinkedHashMap<>();
                    fn.put("name", tc.name);
                    fn.put("arguments", tc.arguments);
                    Map<String, Object> wtc = new LinkedHashMap<>();
                    wtc.put("id", tc.id);
                    wtc.put("type", "function");
                    wtc.put("function", fn);
                    wtcs.add(wtc);
                }
                wm.put("tool_calls", wtcs);
            }
            if (m.toolCallId != null) {
                wm.put("tool_call_id", m.toolCallId);
            }
            if (m.toolName != null) {
                wm.put("name", m.toolName);
            }
            list.add(wm);
        }
        return list;
    }

    private ParsedChoiceResult postChatCompletions(Map<String, Object> payload) {
        String url = buildEndpointUrl("/chat/completions");
        ParsedChoiceResult out = new ParsedChoiceResult();

        try {
            String bodyStr = SimpleJson.stringify(payload);
            HttpResponseData resp = httpTransport.execute("POST", url, buildAuthHeaders(), bodyStr);

            if (resp.statusCode < 200 || resp.statusCode >= 300) {
                Map<String, Object> errRec = SimpleJson.tryParseObject(resp.body);
                if (errRec != null) {
                    Map<String, Object> errObj = SimpleJson.asMap(errRec.get("error"));
                    if (errObj != null) {
                        String detail = SimpleJson.getString(errObj, "message", resp.body);
                        out.errorMessage = "LLM API error (" + resp.statusCode + "): " + detail;
                        return out;
                    }
                }
                out.errorMessage = "LLM API error (" + resp.statusCode + "): " + resp.body;
                return out;
            }

            Map<String, Object> root = SimpleJson.tryParseObject(resp.body);
            if (root == null) {
                out.errorMessage = "Failed to parse JSON response from LLM endpoint.";
                return out;
            }

            List<Object> choices = SimpleJson.asList(root.get("choices"));
            if (choices == null || choices.isEmpty()) {
                out.errorMessage = "LLM response contained no choices.";
                return out;
            }

            Map<String, Object> firstChoice = SimpleJson.asMap(choices.get(0));
            Map<String, Object> messageObj = firstChoice != null ? SimpleJson.asMap(firstChoice.get("message")) : null;
            if (messageObj == null) {
                out.errorMessage = "LLM response choice missing message object.";
                return out;
            }

            Object contentVal = messageObj.get("content");
            if (contentVal instanceof String) {
                out.content = (String) contentVal;
            }

            List<Object> rawToolCalls = SimpleJson.asList(messageObj.get("tool_calls"));
            if (rawToolCalls != null) {
                for (int i = 0; i < rawToolCalls.size(); i++) {
                    Map<String, Object> tcRec = SimpleJson.asMap(rawToolCalls.get(i));
                    if (tcRec == null) {
                        continue;
                    }
                    String tcId = SimpleJson.getString(tcRec, "id", "call_" + (i + 1));
                    Map<String, Object> fnRec = SimpleJson.asMap(tcRec.get("function"));
                    if (fnRec == null) {
                        continue;
                    }
                    String fnName = SimpleJson.getString(fnRec, "name", "");
                    String fnArgs = SimpleJson.getString(fnRec, "arguments", "{}");
                    if (!fnName.isEmpty()) {
                        out.toolCalls.add(new LlmToolCall(tcId, fnName, fnArgs));
                    }
                }
            }
            return out;
        } catch (IOException e) {
            out.errorMessage = "Network error: " + (e.getMessage() != null ? e.getMessage() : "HTTP request failed");
            return out;
        }
    }

    private HttpResponseData defaultHttpExecute(
            String method,
            String urlStr,
            Map<String, String> headers,
            String body
    ) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        activeConnection = conn;
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout("GET".equals(method) ? 10000 : 20000);
            conn.setReadTimeout("GET".equals(method) ? 15000 : 90000);
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    conn.setRequestProperty(entry.getKey(), entry.getValue());
                }
            }
            if (body != null && !"GET".equals(method)) {
                conn.setDoOutput(true);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String respBody = is != null ? readAllUtf8(is) : "";
            return new HttpResponseData(code, respBody);
        } finally {
            activeConnection = null;
            conn.disconnect();
        }
    }

    private static String readAllUtf8(InputStream is) throws IOException {
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
