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
import java.util.concurrent.atomic.AtomicInteger;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGSong;

/**
 * Standalone pure-Java test suite for the ChordCraft Android LLM Composition API.
 * Compile and run with {@code javac --release 17} and {@code java}.
 */
public class ScoreCompositionApiTest {

    private static int passed = 0;
    private static int failed = 0;

    // ---- Test SongStateAdapter with Undo/Redo & Mock PlaybackController ----

    private static final class TestPlaybackController implements ScoreCompositionTools.PlaybackController {
        String state = "stopped";
        int measureNumber = 1;
        int beatIndex = 0;
        double speedMultiplier = 1.0;
        boolean metronomeEnabled = false;
        int loopStartMeasure = 0;
        int loopEndMeasure = 0;

        @Override
        public void play() {
            state = "playing";
        }

        @Override
        public void pause() {
            state = "paused";
        }

        @Override
        public void stop() {
            state = "stopped";
            measureNumber = 1;
            beatIndex = 0;
        }

        @Override
        public void seekToMeasure(int measureNumber) {
            this.measureNumber = measureNumber;
        }

        @Override
        public void setSpeedMultiplier(double multiplier) {
            this.speedMultiplier = multiplier;
        }

        @Override
        public void setMetronomeEnabled(boolean enabled) {
            this.metronomeEnabled = enabled;
        }

        @Override
        public void setLoopRange(int startMeasure, int endMeasure) {
            this.loopStartMeasure = startMeasure;
            this.loopEndMeasure = endMeasure;
        }

        @Override
        public void clearLoopRange() {
            this.loopStartMeasure = 0;
            this.loopEndMeasure = 0;
        }

        @Override
        public ScoreCompositionTools.PlaybackStatusSnapshot getStatus() {
            return new ScoreCompositionTools.PlaybackStatusSnapshot(
                    state, measureNumber, beatIndex, speedMultiplier,
                    metronomeEnabled, loopStartMeasure, loopEndMeasure
            );
        }
    }

    private static final class UndoableTestAdapter implements ScoreCompositionTools.SongStateAdapter {
        private final TGFactory factory = new TGFactory();
        private final TGSongManager songManager = new TGSongManager(factory);
        private final TestPlaybackController playbackController = new TestPlaybackController();
        private TGSong song;
        private final List<TGSong> undoStack = new ArrayList<>();
        private final List<TGSong> redoStack = new ArrayList<>();
        private TGSong pendingBeforeSnapshot;
        int notifyCount = 0;

        UndoableTestAdapter() {
            this.song = songManager.newSong();
        }

        @Override
        public TGSong getSong() {
            return song;
        }

        @Override
        public void setSong(TGSong song) {
            this.song = song;
        }

        @Override
        public void beginBatch(String label) {
            pendingBeforeSnapshot = song.clone(factory);
        }

        @Override
        public void endBatch() {
            if (pendingBeforeSnapshot != null) {
                undoStack.add(pendingBeforeSnapshot);
                redoStack.clear();
                pendingBeforeSnapshot = null;
            }
        }

        @Override
        public void cancelBatch() {
            if (pendingBeforeSnapshot != null) {
                this.song = pendingBeforeSnapshot;
                pendingBeforeSnapshot = null;
            }
        }

        @Override
        public void notifySongChanged() {
            notifyCount++;
        }

        @Override
        public ScoreCompositionTools.PlaybackController getPlaybackController() {
            return playbackController;
        }

        boolean undo() {
            if (undoStack.isEmpty()) {
                return false;
            }
            redoStack.add(song.clone(factory));
            song = undoStack.remove(undoStack.size() - 1);
            return true;
        }

        boolean redo() {
            if (redoStack.isEmpty()) {
                return false;
            }
            undoStack.add(song.clone(factory));
            song = redoStack.remove(redoStack.size() - 1);
            return true;
        }
    }

    // ---- Main Entry Point ----

    public static void main(String[] args) throws Exception {
        testSimpleJson();
        testChordsLibrary();
        testAll18ToolsAndAsciiTab();
        testUndoRedoBatching();
        testLlmClientService();
        testLocalApiServerAndMcp();

        System.out.println();
        System.out.println("=== ScoreCompositionApiTest Summary ===");
        System.out.println("Passed: " + passed + ", Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---- 1. SimpleJson Tests ----

    private static void testSimpleJson() {
        String raw = "{\"name\":\"ChordCraft\\n\\u0041\",\"count\":42,\"ratio\":1.5,\"ok\":true,\"empty\":null,\"arr\":[1,2,\"three\"]}";
        Map<String, Object> parsed = SimpleJson.parseObject(raw);
        assertEquals("ChordCraft\nA", SimpleJson.getString(parsed, "name", ""), "SimpleJson unicode & escape");
        assertEquals(42, SimpleJson.getInt(parsed, "count", 0), "SimpleJson int");
        assertTrue(Math.abs(SimpleJson.getDouble(parsed, "ratio", 0.0) - 1.5) < 1e-6, "SimpleJson double");
        assertTrue(SimpleJson.getBoolean(parsed, "ok", false), "SimpleJson boolean");
        assertTrue(parsed.containsKey("empty") && parsed.get("empty") == null, "SimpleJson null");

        String compact = SimpleJson.stringify(parsed);
        Map<String, Object> roundTrip = SimpleJson.parseObject(compact);
        assertEquals(42, SimpleJson.getInt(roundTrip, "count", 0), "SimpleJson round-trip");

        String pretty = SimpleJson.stringifyPretty(parsed);
        assertTrue(pretty.contains("\n  \"name\": "), "SimpleJson pretty print");
        assertTrue(SimpleJson.tryParseObject("{bad json") == null, "SimpleJson invalid returns null");
    }

    // ---- 2. ChordsLibrary Tests ----

    private static void testChordsLibrary() {
        List<String> chords = ChordsLibrary.listChords();
        assertTrue(chords.size() >= 106, "ChordsLibrary count >= 106 (actual: " + chords.size() + ")");

        List<String> patterns = ChordsLibrary.listStrumPatterns();
        assertEquals(7, patterns.size(), "ChordsLibrary has 7 strum patterns");
        assertTrue(patterns.contains("folk_arpeggio"), "Has folk_arpeggio");
        assertTrue(patterns.contains("metal_chug"), "Has metal_chug");

        ChordsLibrary.ChordVoicing am = ChordsLibrary.getChordInfo("Am");
        assertNotNull(am, "Am chord found");
        assertTrue(Arrays.equals(new int[]{0, 1, 2, 2, 0, -1}, am.strings), "Am voicing strings");

        ChordsLibrary.ChordVoicing cm7Alias = ChordsLibrary.getChordInfo("CM7");
        assertNotNull(cm7Alias, "CM7 alias resolves to Cmaj7");
        assertTrue(Arrays.equals(new int[]{0, 0, 0, 2, 3, -1}, cm7Alias.strings), "CM7 alias voicing");

        ChordsLibrary.ChordVoicing dmin = ChordsLibrary.getChordInfo("Dmin");
        assertNotNull(dmin, "Dmin suffix normalizes to Dm");

        List<ChordsLibrary.StrumStep> arp = ChordsLibrary.getStrumPattern("folk_arpeggio");
        List<ChordsLibrary.ChordStepNote> bassNotes = ChordsLibrary.resolvePatternStepNotes(am, arp.get(0), 6);
        assertEquals(1, bassNotes.size(), "folk_arpeggio bass picks 1 note");
        assertEquals(5, bassNotes.get(0).stringNumber, "Am bass is string 5");
    }

    // ---- 3. All 18 Tools + AsciiTabRenderer Tests ----

    private static void testAll18ToolsAndAsciiTab() {
        UndoableTestAdapter adapter = new UndoableTestAdapter();
        ScoreCompositionTools tools = new ScoreCompositionTools(adapter);

        assertEquals(18, tools.getToolNames().size(), "OpenAI tool definitions count == 18");
        assertEquals(18, tools.getMcpToolDefinitions().size(), "MCP tool definitions count == 18");

        // 1. create_score
        ScoreCompositionTools.ToolExecutionResult rCreate = tools.executeTool("tuxguitar_create_score",
                "{\"title\":\"Test Riff\",\"artist\":\"Tester\",\"tempo\":140,\"time_signature\":\"4/4\","
                        + "\"tracks\":[{\"name\":\"Lead\",\"tuning\":\"standard_6\",\"instrument\":\"distortion_guitar\"}]}");
        assertTrue(rCreate.ok, "tuxguitar_create_score ok");

        // 2. get_score_summary
        ScoreCompositionTools.ToolExecutionResult rSummary = tools.executeTool("tuxguitar_get_score_summary", "{}");
        assertTrue(rSummary.ok, "tuxguitar_get_score_summary ok");
        assertEquals("Test Riff", SimpleJson.getString(rSummary.data, "title", ""), "Score title matches");
        assertEquals(140, SimpleJson.getInt(rSummary.data, "tempo", 0), "Score tempo matches");

        // 3. add_track
        ScoreCompositionTools.ToolExecutionResult rAddTrack = tools.executeTool("tuxguitar_add_track",
                "{\"name\":\"Bass\",\"tuning\":\"bass_4_standard\",\"instrument\":\"electric_bass_finger\"}");
        assertTrue(rAddTrack.ok, "tuxguitar_add_track ok");
        assertEquals(2, adapter.getSong().countTracks(), "Track count == 2");

        // 4. set_track_mix
        ScoreCompositionTools.ToolExecutionResult rMix = tools.executeTool("tuxguitar_set_track_mix",
                "{\"track_number\":2,\"volume\":110,\"balance\":64,\"mute\":false,\"solo\":true,\"capo\":2}");
        assertTrue(rMix.ok, "tuxguitar_set_track_mix ok");
        TGChannel bassCh = tools.getSongManager().getChannel(adapter.getSong(), adapter.getSong().getTrack(1).getChannelId());
        assertEquals(110, (int) bassCh.getVolume(), "Bass volume updated");
        assertTrue(adapter.getSong().getTrack(1).isSolo(), "Bass solo updated");
        assertEquals(2, adapter.getSong().getTrack(1).getOffset(), "Bass capo updated");

        // 5. remove_track
        ScoreCompositionTools.ToolExecutionResult rRemoveTrack = tools.executeTool("tuxguitar_remove_track",
                "{\"track_number\":2}");
        assertTrue(rRemoveTrack.ok, "tuxguitar_remove_track ok");
        assertEquals(1, adapter.getSong().countTracks(), "Track count == 1 after remove");

        // 6. write_measures (with effects, chord, stroke, tuplet)
        String writeJson = "{\"track_number\":1,\"start_measure\":1,\"measures_data\":[{"
                + "\"marker\":\"Intro\","
                + "\"beats\":["
                + "{\"duration\":\"quarter\",\"chord\":\"Am\",\"stroke\":\"down\",\"notes\":[{\"string\":1,\"fret\":5,\"bend_semitones\":2.0}]},"
                + "{\"duration\":\"quarter\",\"notes\":[{\"string\":2,\"fret\":7,\"hammer\":true},{\"string\":3,\"fret\":5,\"vibrato\":true}]},"
                + "{\"duration\":\"quarter\",\"notes\":[{\"string\":4,\"fret\":-1,\"deadNote\":true},{\"string\":1,\"fret\":12,\"harmonic\":\"natural\"}]},"
                + "{\"duration\":\"quarter\",\"notes\":[{\"string\":6,\"fret\":0,\"palmMute\":true,\"ghostNote\":true}]}"
                + "]}]}";
        ScoreCompositionTools.ToolExecutionResult rWrite = tools.executeTool("tuxguitar_write_measures", writeJson);
        assertTrue(rWrite.ok, "tuxguitar_write_measures ok");
        assertNotNull(rWrite.tabPreview, "write_measures returns tabPreview");
        assertTrue(rWrite.tabPreview.contains("M1 [Intro]"), "ASCII tab contains marker");
        assertTrue(rWrite.tabPreview.contains("Am"), "ASCII tab contains chord Am");
        assertTrue(rWrite.tabPreview.contains("5b7"), "ASCII tab contains bend 5b7");
        assertTrue(rWrite.tabPreview.contains("7h"), "ASCII tab contains hammer 7h");
        assertTrue(rWrite.tabPreview.contains("<12>"), "ASCII tab contains harmonic <12>");
        assertTrue(rWrite.tabPreview.contains("P.M."), "ASCII tab contains P.M.");

        // 7. read_measures
        ScoreCompositionTools.ToolExecutionResult rRead = tools.executeTool("tuxguitar_read_measures",
                "{\"track_number\":1,\"start_measure\":1,\"end_measure\":1}");
        assertTrue(rRead.ok, "tuxguitar_read_measures ok");
        List<Object> measures = SimpleJson.asList(rRead.data.get("measures"));
        assertNotNull(measures, "measures list present");
        assertEquals(1, measures.size(), "1 measure read");

        // 8. get_ascii_tab
        ScoreCompositionTools.ToolExecutionResult rAscii = tools.executeTool("tuxguitar_get_ascii_tab",
                "{\"track_number\":1,\"start_measure\":1,\"end_measure\":1}");
        assertTrue(rAscii.ok && rAscii.content.contains("Track: 1."), "tuxguitar_get_ascii_tab ok");

        // 9. get_chord_info
        ScoreCompositionTools.ToolExecutionResult rChordInfo = tools.executeTool("tuxguitar_get_chord_info",
                "{\"chord_name\":\"Cmaj7\"}");
        assertTrue(rChordInfo.ok && "Cmaj7".equals(rChordInfo.data.get("name")), "tuxguitar_get_chord_info ok");

        // 10. list_chords
        ScoreCompositionTools.ToolExecutionResult rListChords = tools.executeTool("tuxguitar_list_chords", "{}");
        assertTrue(rListChords.ok && SimpleJson.getInt(rListChords.data, "count", 0) >= 106, "tuxguitar_list_chords ok");

        // 11. add_riff (multi-measure packing)
        String riffJson = "{\"track_number\":1,\"start_measure\":2,\"default_duration\":\"quarter\",\"notes_list\":["
                + "{\"string\":1,\"fret\":0},{\"string\":1,\"fret\":2},{\"string\":1,\"fret\":3},{\"string\":1,\"fret\":5},"
                + "{\"string\":1,\"fret\":7}]}";
        ScoreCompositionTools.ToolExecutionResult rRiff = tools.executeTool("tuxguitar_add_riff", riffJson);
        assertTrue(rRiff.ok, "tuxguitar_add_riff ok");
        assertTrue(adapter.getSong().countMeasureHeaders() >= 3, "add_riff packed across measures 2 and 3");

        // 12. add_chord_progression
        ScoreCompositionTools.ToolExecutionResult rProg = tools.executeTool("tuxguitar_add_chord_progression",
                "{\"track_number\":1,\"start_measure\":4,\"progression\":[\"Am\",\"F\",\"C\",\"G\"],\"strum_pattern\":\"folk_arpeggio\"}");
        assertTrue(rProg.ok, "tuxguitar_add_chord_progression ok");
        assertEquals(7, adapter.getSong().countMeasureHeaders(), "4 measures added starting at M4 -> total 7");

        // 13. transpose
        ScoreCompositionTools.ToolExecutionResult rTranspose = tools.executeTool("tuxguitar_transpose",
                "{\"track_number\":1,\"semitones\":2,\"try_keep_string\":true}");
        assertTrue(rTranspose.ok, "tuxguitar_transpose ok");

        // 14. add_marker
        ScoreCompositionTools.ToolExecutionResult rMarker = tools.executeTool("tuxguitar_add_marker",
                "{\"measure_number\":4,\"title\":\"Chorus\"}");
        assertTrue(rMarker.ok, "tuxguitar_add_marker ok");
        assertEquals("Chorus", adapter.getSong().getMeasureHeader(3).getMarker().getTitle(), "Marker Chorus set at M4");

        // 15. set_tempo
        ScoreCompositionTools.ToolExecutionResult rTempo = tools.executeTool("tuxguitar_set_tempo",
                "{\"measure_number\":1,\"tempo\":165,\"apply_to_end\":true}");
        assertTrue(rTempo.ok, "tuxguitar_set_tempo ok");
        assertEquals(165, adapter.getSong().getMeasureHeader(0).getTempo().getQuarterValue(), "Tempo updated to 165");

        // 16. set_time_signature
        ScoreCompositionTools.ToolExecutionResult rTs = tools.executeTool("tuxguitar_set_time_signature",
                "{\"measure_number\":1,\"numerator\":3,\"denominator\":4,\"apply_to_end\":true}");
        assertTrue(rTs.ok, "tuxguitar_set_time_signature ok");
        assertEquals(3, adapter.getSong().getMeasureHeader(0).getTimeSignature().getNumerator(), "Time sig 3/4 set");

        // 17. playback_control
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"play\"}").ok, "playback play");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"seek\",\"measure_number\":3}").ok, "playback seek");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"set_speed\",\"speed\":1.25}").ok, "playback speed");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"set_metronome\",\"metronome\":true}").ok, "playback metronome");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"set_loop\",\"measure_number\":2,\"end_measure\":4}").ok, "playback loop");
        ScoreCompositionTools.ToolExecutionResult rStatus = tools.executeTool("tuxguitar_playback_control", "{\"action\":\"status\"}");
        assertEquals("playing", SimpleJson.getString(rStatus.data, "state", ""), "playback state playing");
        assertEquals(3, SimpleJson.getInt(rStatus.data, "measure_number", 0), "playback measure == 3");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"clear_loop\"}").ok, "playback clear_loop");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"pause\"}").ok, "playback pause");
        assertTrue(tools.executeTool("tuxguitar_playback_control", "{\"action\":\"stop\"}").ok, "playback stop");

        // 18. export_ascii
        ScoreCompositionTools.ToolExecutionResult rExport = tools.executeTool("tuxguitar_export_ascii",
                "{\"track_number\":0,\"start_measure\":1,\"end_measure\":4}");
        assertTrue(rExport.ok && rExport.tabPreview != null && rExport.tabPreview.contains("Test Riff"),
                "tuxguitar_export_ascii all tracks ok");
    }

    // ---- 4. Undo / Redo Batching Tests ----

    private static void testUndoRedoBatching() {
        UndoableTestAdapter adapter = new UndoableTestAdapter();
        ScoreCompositionTools tools = new ScoreCompositionTools(adapter);

        String originalName = adapter.getSong().getName();
        ScoreCompositionTools.ToolExecutionResult r = tools.executeTool("tuxguitar_create_score",
                "{\"title\":\"Undoable Song\",\"tempo\":128}");
        assertTrue(r.ok, "Create score for undo test");
        assertEquals("Undoable Song", adapter.getSong().getName(), "Song renamed to Undoable Song");

        assertTrue(adapter.undo(), "Undo succeeded");
        assertEquals(originalName, adapter.getSong().getName(), "Undo restored original song");

        assertTrue(adapter.redo(), "Redo succeeded");
        assertEquals("Undoable Song", adapter.getSong().getName(), "Redo restored Undoable Song");
    }

    // ---- 5. LlmClientService Tests ----

    private static void testLlmClientService() {
        UndoableTestAdapter adapter = new UndoableTestAdapter();
        ScoreCompositionTools tools = new ScoreCompositionTools(adapter);
        LlmClientService client = new LlmClientService(tools);

        // Presets
        assertEquals(4, LlmClientService.LLM_PROVIDER_PRESETS.size(), "4 LLM presets");
        LlmClientService.LlmProviderPreset ollama = client.applyPreset("ollama", false);
        assertNotNull(ollama, "Ollama preset found");
        assertEquals("http://127.0.0.1:11434/v1", client.getConfig().baseUrl, "Ollama baseUrl");

        // Persistence hook
        final LlmClientService.LlmConfig[] savedHolder = new LlmClientService.LlmConfig[1];
        client.setPersistenceHook(new LlmClientService.ConfigPersistenceHook() {
            @Override
            public LlmClientService.LlmConfig load() {
                return savedHolder[0];
            }

            @Override
            public void save(LlmClientService.LlmConfig config) {
                savedHolder[0] = config;
            }
        });
        client.saveConfig();
        assertNotNull(savedHolder[0], "Config saved via persistence hook");

        // Mock HttpTransport for testConnection & 2-round tool calling
        AtomicInteger callCount = new AtomicInteger(0);
        client.setHttpTransport((method, url, headers, body) -> {
            if ("GET".equals(method) && url.endsWith("/models")) {
                return new LlmClientService.HttpResponseData(200, "{\"data\":[]}");
            }
            int round = callCount.incrementAndGet();
            if (round == 1) {
                String resp1 = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"\","
                        + "\"tool_calls\":[{\"id\":\"call_1\",\"type\":\"function\","
                        + "\"function\":{\"name\":\"tuxguitar_set_tempo\",\"arguments\":\"{\\\"measure_number\\\":1,\\\"tempo\\\":155}\"}}]}}]}";
                return new LlmClientService.HttpResponseData(200, resp1);
            } else {
                String resp2 = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Tempo set to 155 BPM.\"}}]}";
                return new LlmClientService.HttpResponseData(200, resp2);
            }
        });

        LlmClientService.ConnectionTestResult connRes = client.testConnection();
        assertTrue(connRes.ok && connRes.statusCode == 200, "testConnection ok");

        LlmClientService.LlmChatMessage reply = client.sendUserMessage("Set tempo to 155", null);
        assertTrue(!reply.isError, "sendUserMessage succeeded");
        assertEquals("Tempo set to 155 BPM.", reply.content, "Final assistant message matches");
        assertEquals(155, adapter.getSong().getMeasureHeader(0).getTempo().getQuarterValue(),
                "Tool call mutated song tempo to 155");
    }

    // ---- 6. LocalApiServer + Live ServerSocket + MCP JSON-RPC Tests ----

    private static void testLocalApiServerAndMcp() throws Exception {
        UndoableTestAdapter adapter = new UndoableTestAdapter();
        ScoreCompositionTools tools = new ScoreCompositionTools(adapter);
        LocalApiServer.LocalServerConfig cfg = new LocalApiServer.LocalServerConfig("127.0.0.1", 0, "secret-token");
        LocalApiServer server = new LocalApiServer(tools, cfg, null);

        // Test in-process auth & MCP
        LocalApiServer.HttpResponsePayload unauth = server.handleHttpRequestForTest(
                "GET", "/api/v1/tools", Collections.emptyMap(), "");
        assertEquals(401, unauth.statusCode, "Bearer token required on /api/v1/tools");

        assertTrue(server.start(), "LocalApiServer started on ephemeral port");
        try {
            int port = server.getBoundPort();
            assertTrue(port > 0, "Bound port > 0");
            String baseUrl = "http://127.0.0.1:" + port;

            // 1. GET /health (no auth required)
            HttpResult health = httpRequest("GET", baseUrl + "/health", null, null);
            assertEquals(200, health.statusCode, "GET /health 200");
            Map<String, Object> healthJson = SimpleJson.parseObject(health.body);
            assertEquals("ok", SimpleJson.getString(healthJson, "status", ""), "health status == ok");
            assertEquals(18, SimpleJson.getInt(healthJson, "tools_count", 0), "health tools_count == 18");

            // 2. GET /api/v1/tools with Bearer token
            HttpResult toolsList = httpRequest("GET", baseUrl + "/api/v1/tools", "secret-token", null);
            assertEquals(200, toolsList.statusCode, "GET /api/v1/tools 200");
            Map<String, Object> toolsJson = SimpleJson.parseObject(toolsList.body);
            assertEquals(18, SimpleJson.getInt(toolsJson, "count", 0), "REST tools count == 18");

            // 3. POST /api/v1/tools/tuxguitar_get_chord_info
            HttpResult chordCall = httpRequest("POST", baseUrl + "/api/v1/tools/tuxguitar_get_chord_info",
                    "secret-token", "{\"chord_name\":\"Am\"}");
            assertEquals(200, chordCall.statusCode, "POST /api/v1/tools/tuxguitar_get_chord_info 200");
            Map<String, Object> chordJson = SimpleJson.parseObject(chordCall.body);
            assertTrue(SimpleJson.getBoolean(chordJson, "ok", false), "REST tool call ok");

            // 4. POST /mcp initialize
            HttpResult mcpInit = httpRequest("POST", baseUrl + "/mcp", "secret-token",
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}");
            assertEquals(200, mcpInit.statusCode, "MCP initialize 200");
            Map<String, Object> initObj = SimpleJson.parseObject(mcpInit.body);
            Map<String, Object> initRes = SimpleJson.asMap(initObj.get("result"));
            assertEquals("2024-11-05", SimpleJson.getString(initRes, "protocolVersion", ""), "MCP protocolVersion");

            // 5. POST /mcp tools/list
            HttpResult mcpList = httpRequest("POST", baseUrl + "/mcp", "secret-token",
                    "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}");
            assertEquals(200, mcpList.statusCode, "MCP tools/list 200");
            Map<String, Object> listObj = SimpleJson.parseObject(mcpList.body);
            Map<String, Object> listRes = SimpleJson.asMap(listObj.get("result"));
            List<Object> mcpTools = SimpleJson.asList(listRes.get("tools"));
            assertEquals(18, mcpTools.size(), "MCP tools/list returns 18 tools");

            // 6. POST /mcp tools/call
            HttpResult mcpCall = httpRequest("POST", baseUrl + "/mcp", "secret-token",
                    "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"tuxguitar_add_marker\",\"arguments\":{\"measure_number\":1,\"title\":\"Verse\"}}}");
            assertEquals(200, mcpCall.statusCode, "MCP tools/call 200");
            Map<String, Object> callObj = SimpleJson.parseObject(mcpCall.body);
            Map<String, Object> callRes = SimpleJson.asMap(callObj.get("result"));
            assertTrue(!SimpleJson.getBoolean(callRes, "isError", true), "MCP tools/call isError == false");
            assertEquals("Verse", adapter.getSong().getMeasureHeader(0).getMarker().getTitle(),
                    "MCP tools/call mutated song marker");
        } finally {
            server.stop();
        }
    }

    private static final class HttpResult {
        final int statusCode;
        final String body;

        HttpResult(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    private static HttpResult httpRequest(String method, String urlStr, String bearerToken, String body) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            if (bearerToken != null) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String respBody = "";
            if (is != null) {
                try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[2048];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                    respBody = new String(out.toByteArray(), StandardCharsets.UTF_8);
                }
            }
            return new HttpResult(code, respBody);
        } finally {
            conn.disconnect();
        }
    }

    // ---- Assertions ----

    private static void assertTrue(boolean cond, String msg) {
        if (cond) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL: " + msg);
        }
    }

    private static void assertNotNull(Object obj, String msg) {
        assertTrue(obj != null, msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        boolean eq = (expected == null) ? (actual == null) : expected.equals(actual);
        if (!eq) {
            failed++;
            System.err.println("FAIL: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        } else {
            passed++;
        }
    }
}
