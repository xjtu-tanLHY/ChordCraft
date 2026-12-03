package com.chordcraft.android.api;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Embedded HTTP + JSON-RPC 2.0 / MCP server via {@link ServerSocket}
 * bound by default to {@code 127.0.0.1:18866}.
 * Endpoints:
 * <ul>
 *   <li>{@code GET /health}</li>
 *   <li>{@code GET /api/v1/tools}</li>
 *   <li>{@code POST /api/v1/tools/:name}</li>
 *   <li>{@code POST /mcp}</li>
 * </ul>
 */
public class LocalApiServer {

    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 18866;

    public static final class LocalServerConfig {
        public String host = DEFAULT_HOST;
        public int port = DEFAULT_PORT;
        public String bearerToken = "";

        public LocalServerConfig() {
        }

        public LocalServerConfig(String host, int port, String bearerToken) {
            this.host = host != null ? host : DEFAULT_HOST;
            this.port = port;
            this.bearerToken = bearerToken != null ? bearerToken : "";
        }

        public LocalServerConfig cloneConfig() {
            return new LocalServerConfig(host, port, bearerToken);
        }
    }

    public static final class LocalServerStatus {
        public final boolean running;
        public final String host;
        public final int port;
        public final int requestCount;
        public final String lastError;

        public LocalServerStatus(boolean running, String host, int port, int requestCount, String lastError) {
            this.running = running;
            this.host = host;
            this.port = port;
            this.requestCount = requestCount;
            this.lastError = lastError;
        }
    }

    public static final class HttpResponsePayload {
        public final int statusCode;
        public final String statusText;
        public final String body;
        public final String contentType;

        public HttpResponsePayload(int statusCode, String statusText, String body, String contentType) {
            this.statusCode = statusCode;
            this.statusText = statusText;
            this.body = body != null ? body : "";
            this.contentType = contentType;
        }
    }

    public interface LocalServerCallbacks {
        default void onStatusChange(LocalServerStatus status) {}
        default void onRequestLog(String method, String path, int statusCode) {}
    }

    private final ScoreCompositionTools scoreTools;
    private LocalServerConfig config = new LocalServerConfig();
    private LocalServerCallbacks callbacks;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger requestCount = new AtomicInteger(0);
    private volatile String lastError = "";
    private volatile ServerSocket serverSocket;
    private volatile Thread acceptThread;
    private volatile ExecutorService workerPool;

    public LocalApiServer(ScoreCompositionTools scoreTools) {
        this(scoreTools, null, null);
    }

    public LocalApiServer(ScoreCompositionTools scoreTools, LocalServerConfig config, LocalServerCallbacks callbacks) {
        if (scoreTools == null) {
            throw new IllegalArgumentException("ScoreCompositionTools must not be null");
        }
        this.scoreTools = scoreTools;
        if (config != null) {
            this.config = config.cloneConfig();
        }
        this.callbacks = callbacks;
    }

    public void setCallbacks(LocalServerCallbacks callbacks) {
        this.callbacks = callbacks;
    }

    public LocalServerConfig getConfig() {
        return config.cloneConfig();
    }

    public void updateConfig(LocalServerConfig config) {
        if (config != null) {
            this.config = config.cloneConfig();
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    public int getBoundPort() {
        ServerSocket ss = serverSocket;
        return ss != null ? ss.getLocalPort() : config.port;
    }

    public LocalServerStatus getStatus() {
        return new LocalServerStatus(running.get(), config.host, getBoundPort(), requestCount.get(), lastError);
    }

    public synchronized boolean start() {
        return start(null);
    }

    public synchronized boolean start(LocalServerConfig overrideConfig) {
        if (overrideConfig != null) {
            this.config = overrideConfig.cloneConfig();
        }
        if (running.get()) {
            return true;
        }
        try {
            InetAddress addr = InetAddress.getByName(config.host);
            ServerSocket ss = new ServerSocket(config.port, 16, addr);
            this.serverSocket = ss;
            this.lastError = "";
            this.running.set(true);
            this.workerPool = Executors.newCachedThreadPool();

            Thread t = new Thread(() -> acceptLoop(ss), "ChordCraft-LocalApiServer");
            t.setDaemon(true);
            this.acceptThread = t;
            t.start();

            emitStatus();
            return true;
        } catch (IOException e) {
            this.lastError = e.getMessage() != null ? e.getMessage() : "Failed to bind ServerSocket";
            this.running.set(false);
            this.serverSocket = null;
            emitStatus();
            return false;
        }
    }

    public synchronized void stop() {
        running.set(false);
        ServerSocket ss = serverSocket;
        serverSocket = null;
        if (ss != null) {
            try {
                ss.close();
            } catch (IOException ignored) {
            }
        }
        ExecutorService pool = workerPool;
        workerPool = null;
        if (pool != null) {
            pool.shutdownNow();
        }
        acceptThread = null;
        emitStatus();
    }

    private void acceptLoop(ServerSocket ss) {
        while (running.get() && !ss.isClosed()) {
            try {
                Socket client = ss.accept();
                ExecutorService pool = workerPool;
                if (pool != null && !pool.isShutdown()) {
                    pool.submit(() -> handleClientSocket(client));
                } else {
                    client.close();
                }
            } catch (IOException e) {
                if (running.get()) {
                    lastError = e.getMessage() != null ? e.getMessage() : "Accept error";
                    emitStatus();
                }
                break;
            }
        }
    }

    private void handleClientSocket(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(10000);
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();

            byte[] headerBuf = readUntilHeaderEnd(in);
            if (headerBuf == null) {
                return;
            }
            String headerText = new String(headerBuf, StandardCharsets.UTF_8);
            String[] lines = headerText.split("\r\n");
            if (lines.length == 0) {
                return;
            }

            String[] reqLineParts = lines[0].trim().split(" ");
            String method = reqLineParts.length >= 1 ? reqLineParts[0].toUpperCase(Locale.ROOT) : "GET";
            String rawTarget = reqLineParts.length >= 2 ? reqLineParts[1] : "/";
            int qIdx = rawTarget.indexOf('?');
            String path = qIdx >= 0 ? rawTarget.substring(0, qIdx) : rawTarget;

            Map<String, String> headers = new LinkedHashMap<>();
            int contentLength = 0;
            for (int i = 1; i < lines.length; i++) {
                int colonIdx = lines[i].indexOf(':');
                if (colonIdx > 0) {
                    String key = lines[i].substring(0, colonIdx).trim().toLowerCase(Locale.ROOT);
                    String val = lines[i].substring(colonIdx + 1).trim();
                    headers.put(key, val);
                    if ("content-length".equals(key)) {
                        try {
                            contentLength = Math.max(0, Integer.parseInt(val));
                        } catch (NumberFormatException ignored) {
                            contentLength = 0;
                        }
                    }
                }
            }

            String body = "";
            if (contentLength > 0) {
                byte[] bodyBytes = readExactBytes(in, contentLength);
                body = new String(bodyBytes, StandardCharsets.UTF_8);
            }

            HttpResponsePayload resp = dispatchHttpRequest(method, path, headers, body);
            writeHttpResponse(out, resp);
        } catch (IOException ignored) {
        }
    }

    /**
     * Synchronous request dispatcher (also usable directly in unit tests).
     */
    public HttpResponsePayload handleHttpRequestForTest(
            String method,
            String path,
            Map<String, String> headers,
            String body
    ) {
        return dispatchHttpRequest(
                method != null ? method.toUpperCase(Locale.ROOT) : "GET",
                path != null ? path : "/",
                headers != null ? headers : Collections.emptyMap(),
                body != null ? body : ""
        );
    }

    private HttpResponsePayload dispatchHttpRequest(
            String method,
            String path,
            Map<String, String> headers,
            String body
    ) {
        requestCount.incrementAndGet();

        if ("OPTIONS".equals(method)) {
            HttpResponsePayload resp = new HttpResponsePayload(204, "No Content", "", "text/plain; charset=utf-8");
            logRequest(method, path, resp.statusCode);
            return resp;
        }

        if ("GET".equals(method) && "/health".equals(path)) {
            ScoreCompositionTools.ToolExecutionResult summaryRes =
                    scoreTools.executeTool("tuxguitar_get_score_summary", Collections.emptyMap());
            Map<String, Object> healthObj = new LinkedHashMap<>();
            healthObj.put("status", "ok");
            healthObj.put("service", "chordcraft-android-local-api");
            healthObj.put("version", "1.0.0");
            healthObj.put("host", config.host);
            healthObj.put("port", getBoundPort());
            healthObj.put("auth_required", config.bearerToken != null && !config.bearerToken.trim().isEmpty());
            healthObj.put("tools_count", scoreTools.getToolNames().size());
            healthObj.put("song", summaryRes.data);
            HttpResponsePayload resp = jsonResponse(200, "OK", healthObj);
            logRequest(method, path, resp.statusCode);
            return resp;
        }

        // Optional Bearer token check for /api/v1/* and /mcp
        String expectedToken = config.bearerToken != null ? config.bearerToken.trim() : "";
        if (!expectedToken.isEmpty()) {
            String authHeader = getHeaderIgnoreCase(headers, "authorization");
            if (!("Bearer " + expectedToken).equals(authHeader)) {
                HttpResponsePayload resp = jsonResponse(401, "Unauthorized",
                        Collections.singletonMap("error", "Missing or invalid Bearer token."));
                logRequest(method, path, resp.statusCode);
                return resp;
            }
        }

        if ("GET".equals(method) && "/api/v1/tools".equals(path)) {
            List<Map<String, Object>> openAiTools = scoreTools.getOpenAiToolDefinitions();
            List<Map<String, Object>> mcpTools = scoreTools.getMcpToolDefinitions();
            Map<String, Object> bodyObj = new LinkedHashMap<>();
            bodyObj.put("count", openAiTools.size());
            bodyObj.put("tools", openAiTools);
            bodyObj.put("mcp_tools", mcpTools);
            HttpResponsePayload resp = jsonResponse(200, "OK", bodyObj);
            logRequest(method, path, resp.statusCode);
            return resp;
        }

        String toolPrefix = "/api/v1/tools/";
        if ("POST".equals(method) && path.startsWith(toolPrefix)) {
            String toolName = path.substring(toolPrefix.length()).trim();
            if (!scoreTools.getToolNames().contains(toolName)) {
                HttpResponsePayload resp = jsonResponse(404, "Not Found",
                        Collections.singletonMap("error", "Unknown tool: " + toolName));
                logRequest(method, path, resp.statusCode);
                return resp;
            }
            Map<String, Object> parsedArgs = SimpleJson.tryParseObject(body);
            if (parsedArgs == null) {
                HttpResponsePayload resp = jsonResponse(400, "Bad Request",
                        Collections.singletonMap("error", "Request body must be a valid JSON object."));
                logRequest(method, path, resp.statusCode);
                return resp;
            }

            ScoreCompositionTools.ToolExecutionResult execRes = scoreTools.executeTool(toolName, parsedArgs);
            Map<String, Object> outObj = new LinkedHashMap<>();
            outObj.put("ok", execRes.ok);
            outObj.put("tool", execRes.toolName);
            outObj.put("result", execRes.data);
            if (execRes.tabPreview != null) {
                outObj.put("tab_preview", execRes.tabPreview);
            }
            HttpResponsePayload resp = jsonResponse(
                    execRes.ok ? 200 : 400,
                    execRes.ok ? "OK" : "Bad Request",
                    outObj
            );
            logRequest(method, path, resp.statusCode);
            return resp;
        }

        if ("POST".equals(method) && "/mcp".equals(path)) {
            HttpResponsePayload resp = handleMcpJsonRpc(body);
            logRequest(method, path, resp.statusCode);
            return resp;
        }

        HttpResponsePayload resp = jsonResponse(404, "Not Found",
                Collections.singletonMap("error", "Route not found: " + method + " " + path));
        logRequest(method, path, resp.statusCode);
        return resp;
    }

    private HttpResponsePayload handleMcpJsonRpc(String bodyText) {
        Map<String, Object> rpcReq = SimpleJson.tryParseObject(bodyText);
        if (rpcReq == null) {
            return jsonResponse(400, "Bad Request", buildJsonRpcError(0, -32700, "Parse error"));
        }

        Object rpcId = rpcReq.get("id");
        String method = SimpleJson.getString(rpcReq, "method", "");
        Map<String, Object> params = SimpleJson.asMap(rpcReq.get("params"));
        if (params == null) {
            params = Collections.emptyMap();
        }

        if ("notifications/initialized".equals(method)) {
            if (rpcId == null) {
                return new HttpResponsePayload(202, "Accepted", "", "text/plain; charset=utf-8");
            }
            return jsonResponse(200, "OK", buildJsonRpcResult(rpcId, Collections.emptyMap()));
        }

        if ("initialize".equals(method)) {
            Map<String, Object> toolsCap = Collections.singletonMap("listChanged", false);
            Map<String, Object> caps = Collections.singletonMap("tools", toolsCap);
            Map<String, Object> serverInfo = new LinkedHashMap<>();
            serverInfo.put("name", "ChordCraft-Android-MCP");
            serverInfo.put("version", "1.0.0");

            Map<String, Object> initResult = new LinkedHashMap<>();
            initResult.put("protocolVersion", "2024-11-05");
            initResult.put("capabilities", caps);
            initResult.put("serverInfo", serverInfo);
            return jsonResponse(200, "OK", buildJsonRpcResult(rpcId, initResult));
        }

        if ("ping".equals(method)) {
            return jsonResponse(200, "OK", buildJsonRpcResult(rpcId, Collections.emptyMap()));
        }

        if ("tools/list".equals(method)) {
            Map<String, Object> listResult = Collections.singletonMap("tools", scoreTools.getMcpToolDefinitions());
            return jsonResponse(200, "OK", buildJsonRpcResult(rpcId, listResult));
        }

        if ("tools/call".equals(method)) {
            String toolName = SimpleJson.getString(params, "name", "");
            if (toolName.isEmpty()) {
                return jsonResponse(200, "OK",
                        buildJsonRpcError(rpcId, -32602, "Invalid params: missing tool name"));
            }
            Map<String, Object> toolArgs = SimpleJson.asMap(params.get("arguments"));
            if (toolArgs == null) {
                toolArgs = Collections.emptyMap();
            }
            ScoreCompositionTools.ToolExecutionResult execRes = scoreTools.executeTool(toolName, toolArgs);
            Map<String, Object> contentItem = new LinkedHashMap<>();
            contentItem.put("type", "text");
            contentItem.put("text", execRes.content);

            Map<String, Object> callResult = new LinkedHashMap<>();
            callResult.put("content", Collections.singletonList(contentItem));
            callResult.put("isError", !execRes.ok);
            return jsonResponse(200, "OK", buildJsonRpcResult(rpcId, callResult));
        }

        return jsonResponse(200, "OK",
                buildJsonRpcError(rpcId, -32601, "Method not found: " + method));
    }

    private static Map<String, Object> buildJsonRpcResult(Object id, Map<String, Object> result) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("jsonrpc", "2.0");
        out.put("result", result);
        if (id != null) {
            out.put("id", id);
        }
        return out;
    }

    private static Map<String, Object> buildJsonRpcError(Object id, int code, String message) {
        Map<String, Object> errObj = new LinkedHashMap<>();
        errObj.put("code", code);
        errObj.put("message", message);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("jsonrpc", "2.0");
        out.put("error", errObj);
        if (id != null) {
            out.put("id", id);
        }
        return out;
    }

    private static HttpResponsePayload jsonResponse(int statusCode, String statusText, Object payload) {
        return new HttpResponsePayload(
                statusCode,
                statusText,
                SimpleJson.stringify(payload),
                "application/json; charset=utf-8"
        );
    }

    private static String getHeaderIgnoreCase(Map<String, String> headers, String target) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().toLowerCase(Locale.ROOT).equals(target)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private void emitStatus() {
        if (callbacks != null) {
            callbacks.onStatusChange(getStatus());
        }
    }

    private void logRequest(String method, String path, int statusCode) {
        emitStatus();
        if (callbacks != null) {
            callbacks.onRequestLog(method, path, statusCode);
        }
    }

    private static byte[] readUntilHeaderEnd(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int state = 0;
        int b;
        while ((b = in.read()) != -1) {
            buf.write(b);
            if (state == 0 && b == '\r') {
                state = 1;
            } else if (state == 1 && b == '\n') {
                state = 2;
            } else if (state == 2 && b == '\r') {
                state = 3;
            } else if (state == 3 && b == '\n') {
                byte[] all = buf.toByteArray();
                byte[] headersOnly = new byte[all.length - 4];
                System.arraycopy(all, 0, headersOnly, 0, headersOnly.length);
                return headersOnly;
            } else {
                state = (b == '\r') ? 1 : 0;
            }
            if (buf.size() > 65536) {
                throw new IOException("HTTP headers too large");
            }
        }
        return null;
    }

    private static byte[] readExactBytes(InputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        int offset = 0;
        while (offset < length) {
            int n = in.read(data, offset, length - offset);
            if (n < 0) {
                break;
            }
            offset += n;
        }
        if (offset < length) {
            byte[] trimmed = new byte[offset];
            System.arraycopy(data, 0, trimmed, 0, offset);
            return trimmed;
        }
        return data;
    }

    private static void writeHttpResponse(OutputStream out, HttpResponsePayload resp) throws IOException {
        byte[] bodyBytes = resp.body.getBytes(StandardCharsets.UTF_8);
        String headerStr = "HTTP/1.1 " + resp.statusCode + " " + resp.statusText + "\r\n"
                + "Content-Type: " + resp.contentType + "\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n"
                + "Access-Control-Allow-Headers: Content-Type, Authorization\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headerStr.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }
}
