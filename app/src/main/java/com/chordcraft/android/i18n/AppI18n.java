package com.chordcraft.android.i18n;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reactive bilingual localization manager ('en' | 'zh-CN') for ChordCraft Android.
 * Persists user selection via SharedPreferences and notifies live UI listeners immediately.
 */
public final class AppI18n {

    public static final String LANG_EN = "en";
    public static final String LANG_ZH_CN = "zh-CN";

    private static final String PREFS_NAME = "chordcraft_i18n";
    private static final String KEY_LANGUAGE = "app_language";

    public interface Listener {
        void onLanguageChanged(String language);
    }

    private static final Map<String, String> EN_STRINGS;
    private static final Map<String, String> ZH_CN_STRINGS;

    static {
        Map<String, String> en = new HashMap<>();
        en.put("app.name", "ChordCraft");
        en.put("app.brand", "CHORDCRAFT ANDROID");

        // Navigation
        en.put("nav.section.workspace", "WORKSPACE");
        en.put("nav.section.intelligence", "INTELLIGENCE");
        en.put("nav.section.system", "SYSTEM");
        en.put("nav.editor", "Score Editor");
        en.put("nav.mixer", "Tracks & Mixer");
        en.put("nav.effects", "Effects & Measure");
        en.put("nav.ai", "AI Composer");
        en.put("nav.settings", "API & Settings");
        en.put("nav.tracks", "TRACKS");

        // Toolbar
        en.put("toolbar.play", "\u25B6 Play");
        en.put("toolbar.pause", "\u275A\u275A Pause");
        en.put("toolbar.metronomeOn", "\u2669 On");
        en.put("toolbar.undo", "Undo");
        en.put("toolbar.redo", "Redo");
        en.put("toolbar.file", "File");
        en.put("toolbar.aiOn", "\u2726 AI On");
        en.put("toolbar.ai", "\u2726 AI");
        en.put("toolbar.untitled", "Untitled Score");

        // Status bar
        en.put("status.sf2Ready", "SF2 Ready");
        en.put("status.synthFallback", "Synth Fallback");
        en.put("status.mcp", "MCP");
        en.put("status.modified", "Modified");
        en.put("status.saved", "Saved");
        en.put("status.measurePrefix", "M");
        en.put("status.beatPrefix", "B");
        en.put("status.stringPrefix", "Str");
        en.put("status.trackPrefix", "Track");

        // Quick editor tray
        en.put("tray.fretboard", "Fretboard & Chords");
        en.put("tray.effects", "Effects & Measure");
        en.put("tray.ascii", "ASCII Tab");
        en.put("tray.collapse", "\u25BC Collapse");
        en.put("tray.expand", "\u25B2 Expand");
        en.put("tray.asciiTitle", "ASCII Tablature Preview");

        // File modal
        en.put("file.title", "Open, Save & Export Score");
        en.put("file.linked", "Linked");
        en.put("file.unsaved", "Unsaved");
        en.put("file.openPicker", "Open via Document Picker (.tg/.gp3-5/.mid)");
        en.put("file.close", "Close");
        en.put("file.exportFormat", "Export / Save Format");
        en.put("file.savePicker", "Save / Export");
        en.put("file.viaPicker", "via Picker");
        en.put("file.sandboxSave", "Quick Save to Sandbox");
        en.put("file.sandboxList", "Sandbox Saved Scores");
        en.put("file.openBtn", "Open");
        en.put("file.errNoContext", "Application context unavailable.");
        en.put("file.errNoSandbox", "Sandbox directory unavailable.");
        en.put("file.errOpenFailed", "Failed to open file.");
        en.put("file.errExportFailed", "Failed to export file.");
        en.put("file.errSandboxSave", "Sandbox save failed.");

        // TrackMixerPanel
        en.put("mixer.title", "Tracks & Mixer");
        en.put("mixer.addTrack", "+ Track");
        en.put("mixer.clone", "Clone");
        en.put("mixer.remove", "Remove");
        en.put("mixer.tab.mixer", "Mixer");
        en.put("mixer.tab.tuning", "Tuning");
        en.put("mixer.tab.instrument", "Instrument");
        en.put("mixer.name", "Name");
        en.put("mixer.namePlaceholder", "Track name");
        en.put("mixer.save", "Save");
        en.put("mixer.volume", "Volume");
        en.put("mixer.balance", "Balance");
        en.put("mixer.capo", "Capo / Offset");
        en.put("mixer.percussion", "Percussion");
        en.put("mixer.capoLabel", "Capo");
        en.put("mixer.strUnit", "str");
        en.put("mixer.bank128", "Bank 128");

        // FretboardChordPanel
        en.put("fret.duration", "Duration");
        en.put("fret.rest", "Rest");
        en.put("fret.tie", "Tie");
        en.put("fret.del", "Del");
        en.put("fret.quickChords", "Quick Chords");
        en.put("fret.modeStrum", "Chord + Notes");
        en.put("fret.modeDiagram", "Diagram Only");
        en.put("fret.clear", "Clear");

        // EffectsPalettePanel
        en.put("fx.title", "Inspector");
        en.put("fx.tab.effects", "Note & Beat");
        en.put("fx.tab.measure", "Measure & Key");
        en.put("fx.noNote", "No Note");
        en.put("fx.fretLabel", "Fret");
        en.put("fx.articulations", "Articulations & Dynamics");
        en.put("fx.harmonic", "Harmonic");
        en.put("fx.bend", "Bend");
        en.put("fx.grace", "Grace");
        en.put("fx.trillTrem", "Trill / Trem");
        en.put("fx.pickStroke", "Pick Stroke");
        en.put("fx.arpeggio", "Arpeggio");
        en.put("fx.pickUp", "\u2191 Up");
        en.put("fx.pickDown", "\u2193 Down");
        en.put("fx.down", "Down");
        en.put("fx.up", "Up");
        en.put("fx.none", "None");
        en.put("fx.clear", "Clear");
        en.put("fx.hammer", "Hammer");
        en.put("fx.slide", "Slide");
        en.put("fx.bendLabel", "Bend");
        en.put("fx.trill1", "Trill +1");
        en.put("fx.trill2", "Trill +2");
        en.put("fx.trem8", "Trem 8th");
        en.put("fx.trem16", "Trem 16th");
        en.put("fx.diveBar", "Dive Bar");
        en.put("fx.measureOf", "Measure");
        en.put("fx.of", "of");
        en.put("fx.applyToEnd", "Apply: To End");
        en.put("fx.applyMeasureOnly", "Apply: Measure Only");
        en.put("fx.tempo", "Tempo");
        en.put("fx.timeSig", "Time Sig");
        en.put("fx.keySig", "Key Sig");
        en.put("fx.clef", "Clef");
        en.put("fx.repeats", "Repeats");
        en.put("fx.repeatOpen", "||: Open");
        en.put("fx.repeatClose", ":|| Close");
        en.put("fx.marker", "Marker");
        en.put("fx.markerPlaceholder", "Section title");
        en.put("fx.set", "Set");
        en.put("fx.transpose", "Transpose");
        en.put("fx.scopeTrack", "Active Track");
        en.put("fx.scopeAll", "All Tracks");
        en.put("fx.clef.treble", "Treble");
        en.put("fx.clef.bass", "Bass");
        en.put("fx.clef.tenor", "Tenor");
        en.put("fx.clef.alto", "Alto");

        // Boolean effects
        en.put("fx.bool.vibrato", "Vibrato");
        en.put("fx.bool.hammer", "Hammer / Pull");
        en.put("fx.bool.slide", "Slide");
        en.put("fx.bool.palmMute", "Palm Mute");
        en.put("fx.bool.ghost", "Ghost");
        en.put("fx.bool.dead", "Dead (X)");
        en.put("fx.bool.letRing", "Let Ring");
        en.put("fx.bool.staccato", "Staccato");
        en.put("fx.bool.accent", "Accent");
        en.put("fx.bool.heavyAccent", "Heavy Accent");
        en.put("fx.bool.tapping", "Tapping");
        en.put("fx.bool.slapping", "Slapping");
        en.put("fx.bool.popping", "Popping");
        en.put("fx.bool.fadeIn", "Fade In");

        // LlmAssistantPanel
        en.put("ai.title", "AI Composer");
        en.put("ai.ready", "Ready");
        en.put("ai.connecting", "Connecting...");
        en.put("ai.cancelling", "Cancelling...");
        en.put("ai.clear", "Clear");
        en.put("ai.you", "You");
        en.put("ai.toolsPrefix", "Tools");
        en.put("ai.configureKey", "Configure API Key");
        en.put("ai.welcomeTitle", "Compose with ChordCraft AI");
        en.put("ai.welcomeDesc", "Ask the assistant to write fingerstyle intros, add chord progressions, compose riffs, set tempo/markers, or inspect tablature. All edits support 1-click Undo.");
        en.put("ai.inputPlaceholder", "Ask AI to compose, arrange, or inspect...");
        en.put("ai.send", "Send");
        en.put("ai.stop", "Stop");
        en.put("ai.undoBatch", "Undo AI Batch");
        en.put("ai.rev", "Rev");
        en.put("ai.undo", "Undo");
        en.put("ai.prompt.1", "Write 4-bar fingerstyle intro in Am");
        en.put("ai.prompt.2", "Add Em-C-G-D folk arpeggio");
        en.put("ai.prompt.3", "Transpose lead +2 semitones");
        en.put("ai.prompt.4", "Inspect & summarize score");

        // SettingsPanel
        en.put("settings.title", "API & Settings");
        en.put("settings.subtitle", "Configure language, OpenAI-compatible LLM composition, local MCP server, AudioTrack/Gervill synth, and layout.");
        en.put("settings.langTitle", "Language / \u8BED\u8A00");
        en.put("settings.langDesc", "Switch interface language immediately (persisted locally).");
        en.put("settings.llmTitle", "LLM Composition API");
        en.put("settings.llmCompat", "OpenAI-Compatible");
        en.put("settings.baseUrl", "Base URL");
        en.put("settings.apiKey", "API Key (stored locally in Android SharedPreferences)");
        en.put("settings.apiKeyPlaceholder", "sk-... (optional for local Ollama)");
        en.put("settings.model", "Model");
        en.put("settings.temperature", "Temperature");
        en.put("settings.save", "Save Settings");
        en.put("settings.savedBadge", "Saved");
        en.put("settings.testConn", "Test Connection");
        en.put("settings.testing", "Testing...");
        en.put("settings.mcpTitle", "Local HTTP & MCP Server");
        en.put("settings.listening", "Listening");
        en.put("settings.stopped", "Stopped");
        en.put("settings.serverRunning", "Server Running");
        en.put("settings.serverStopped", "Server Stopped");
        en.put("settings.requestsServed", "Requests served");
        en.put("settings.host", "Host");
        en.put("settings.port", "Port");
        en.put("settings.bearer", "Bearer Token (Optional)");
        en.put("settings.bearerPlaceholder", "Leave empty for local open access");
        en.put("settings.endpoints", "Endpoints (select to copy)");
        en.put("settings.audioTitle", "Audio & Score Display");
        en.put("settings.sf2Ready", "SF2 Ready");
        en.put("settings.fallbackSynth", "Fallback Synth");
        en.put("settings.sf2LoadedDetail", "Gervill SF2 Loaded");
        en.put("settings.presetsUnit", "presets");
        en.put("settings.fallbackDetail", "AudioTrack Synth Fallback");
        en.put("settings.masterVolume", "Master Volume");
        en.put("settings.metronome", "Metronome");
        en.put("settings.scoreLayout", "Score Layout");
        en.put("settings.layoutVertical", "Vertical Page");
        en.put("settings.layoutHorizontal", "Horizontal Strip");
        en.put("settings.displayLayers", "Display Layers");
        en.put("settings.flag.score", "Standard Score");
        en.put("settings.flag.tab", "Tablature");
        en.put("settings.flag.multitrack", "Multi-Track");
        en.put("settings.flag.compact", "Compact Mode");
        en.put("settings.flag.chordName", "Chord Names");
        en.put("settings.flag.chordDiagram", "Chord Diagrams");
        en.put("settings.flag.playhead", "Playhead Highlight");
        en.put("settings.resetDemo", "Reset to Demo Song");
        en.put("settings.newEmpty", "New Empty Score");

        // ScoreCanvas
        en.put("canvas.emptyScore", "No tracks or measures in current score.");
        en.put("canvas.zoomReset", "Reset Zoom");
        EN_STRINGS = Collections.unmodifiableMap(en);

        Map<String, String> zh = new HashMap<>();
        zh.put("app.name", "ChordCraft \u5F26\u97F3\u5DE5\u574A");
        zh.put("app.brand", "CHORDCRAFT \u00B7 \u5F26\u97F3\u5DE5\u574A");

        // Navigation
        zh.put("nav.section.workspace", "\u5DE5\u4F5C\u533A");
        zh.put("nav.section.intelligence", "\u667A\u80FD\u7F16\u66F2");
        zh.put("nav.section.system", "\u7CFB\u7EDF");
        zh.put("nav.editor", "\u4E50\u8C31\u7F16\u8F91");
        zh.put("nav.mixer", "\u97F3\u8F68\u4E0E\u6DF7\u97F3");
        zh.put("nav.effects", "\u594F\u6CD5\u4E0E\u5C0F\u8282");
        zh.put("nav.ai", "AI \u7F16\u66F2\u52A9\u624B");
        zh.put("nav.settings", "API \u4E0E\u8BBE\u7F6E");
        zh.put("nav.tracks", "\u97F3\u8F68\u5217\u8868");

        // Toolbar
        zh.put("toolbar.play", "\u25B6 \u64AD\u653E");
        zh.put("toolbar.pause", "\u275A\u275A \u6682\u505C");
        zh.put("toolbar.metronomeOn", "\u2669 \u5F00");
        zh.put("toolbar.undo", "\u64A4\u9500");
        zh.put("toolbar.redo", "\u91CD\u505A");
        zh.put("toolbar.file", "\u6587\u4EF6");
        zh.put("toolbar.aiOn", "\u2726 AI \u5F00");
        zh.put("toolbar.ai", "\u2726 AI");
        zh.put("toolbar.untitled", "\u672A\u547D\u540D\u4E50\u8C31");

        // Status bar
        zh.put("status.sf2Ready", "SF2 \u97F3\u8272\u5E93\u5C31\u7EEA");
        zh.put("status.synthFallback", "\u5408\u6210\u5668\u515C\u5E95");
        zh.put("status.mcp", "MCP \u670D\u52A1");
        zh.put("status.modified", "\u672A\u4FDD\u5B58");
        zh.put("status.saved", "\u5DF2\u4FDD\u5B58");
        zh.put("status.measurePrefix", "\u7B2C");
        zh.put("status.beatPrefix", "\u62CD");
        zh.put("status.stringPrefix", "\u5F26");
        zh.put("status.trackPrefix", "\u97F3\u8F68");

        // Quick editor tray
        zh.put("tray.fretboard", "\u6307\u677F\u4E0E\u548C\u5F26");
        zh.put("tray.effects", "\u594F\u6CD5\u4E0E\u5C0F\u8282");
        zh.put("tray.ascii", "ASCII \u516D\u7EBF\u8C31");
        zh.put("tray.collapse", "\u25BC \u6536\u8D77");
        zh.put("tray.expand", "\u25B2 \u5C55\u5F00");
        zh.put("tray.asciiTitle", "ASCII \u516D\u7EBF\u8C31\u9884\u89C8");

        // File modal
        zh.put("file.title", "\u6253\u5F00\u3001\u4FDD\u5B58\u4E0E\u5BFC\u51FA\u4E50\u8C31");
        zh.put("file.linked", "\u5DF2\u5173\u8054\u6587\u4EF6");
        zh.put("file.unsaved", "\u672A\u4FDD\u5B58");
        zh.put("file.openPicker", "\u4ECE\u6587\u4EF6\u9009\u62E9\u5668\u6253\u5F00 (.tg/.gp3-5/.mid)");
        zh.put("file.close", "\u5173\u95ED");
        zh.put("file.exportFormat", "\u5BFC\u51FA / \u4FDD\u5B58\u683C\u5F0F");
        zh.put("file.savePicker", "\u5BFC\u51FA");
        zh.put("file.viaPicker", "\u5230\u7CFB\u7EDF\u6587\u4EF6");
        zh.put("file.sandboxSave", "\u5FEB\u901F\u4FDD\u5B58\u5230\u5E94\u7528\u6C99\u76D2");
        zh.put("file.sandboxList", "\u6C99\u76D2\u5DF2\u4FDD\u5B58\u4E50\u8C31");
        zh.put("file.openBtn", "\u6253\u5F00");
        zh.put("file.errNoContext", "\u65E0\u6CD5\u83B7\u53D6\u5E94\u7528\u4E0A\u4E0B\u6587\u3002");
        zh.put("file.errNoSandbox", "\u6C99\u76D2\u76EE\u5F55\u4E0D\u53EF\u7528\u3002");
        zh.put("file.errOpenFailed", "\u6253\u5F00\u6587\u4EF6\u5931\u8D25\u3002");
        zh.put("file.errExportFailed", "\u5BFC\u51FA\u6587\u4EF6\u5931\u8D25\u3002");
        zh.put("file.errSandboxSave", "\u6C99\u76D2\u4FDD\u5B58\u5931\u8D25\u3002");

        // TrackMixerPanel
        zh.put("mixer.title", "\u97F3\u8F68\u4E0E\u6DF7\u97F3");
        zh.put("mixer.addTrack", "+ \u65B0\u5EFA\u97F3\u8F68");
        zh.put("mixer.clone", "\u514B\u9686");
        zh.put("mixer.remove", "\u5220\u9664");
        zh.put("mixer.tab.mixer", "\u6DF7\u97F3\u53F0");
        zh.put("mixer.tab.tuning", "\u8C03\u5F26");
        zh.put("mixer.tab.instrument", "\u4E50\u5668\u97F3\u8272");
        zh.put("mixer.name", "\u540D\u79F0");
        zh.put("mixer.namePlaceholder", "\u97F3\u8F68\u540D\u79F0");
        zh.put("mixer.save", "\u4FDD\u5B58");
        zh.put("mixer.volume", "\u97F3\u91CF");
        zh.put("mixer.balance", "\u58F0\u50CF\u5E73\u8861");
        zh.put("mixer.capo", "\u53D8\u8C03\u5939 / \u79FB\u8C03");
        zh.put("mixer.percussion", "\u6253\u51FB\u4E50");
        zh.put("mixer.capoLabel", "\u53D8\u8C03\u5939");
        zh.put("mixer.strUnit", "\u5F26");
        zh.put("mixer.bank128", "\u6253\u51FB\u4E50\u5E93 128");

        // FretboardChordPanel
        zh.put("fret.duration", "\u65F6\u503C");
        zh.put("fret.rest", "\u4F11\u6B62\u7B26");
        zh.put("fret.tie", "\u5EF6\u97F3\u7EBF");
        zh.put("fret.del", "\u6E05\u9664");
        zh.put("fret.quickChords", "\u5FEB\u6377\u548C\u5F26");
        zh.put("fret.modeStrum", "\u548C\u5F26+\u97F3\u7B26");
        zh.put("fret.modeDiagram", "\u4EC5\u548C\u5F26\u56FE");
        zh.put("fret.clear", "\u6E05\u9664\u548C\u5F26");

        // EffectsPalettePanel
        zh.put("fx.title", "\u5C5E\u6027\u68C0\u67E5\u5668");
        zh.put("fx.tab.effects", "\u97F3\u7B26\u4E0E\u62CD");
        zh.put("fx.tab.measure", "\u5C0F\u8282\u4E0E\u8C03\u53F7");
        zh.put("fx.noNote", "\u65E0\u97F3\u7B26");
        zh.put("fx.fretLabel", "\u54C1\u4F4D");
        zh.put("fx.articulations", "\u6F14\u594F\u6280\u6CD5\u4E0E\u529B\u5EA6");
        zh.put("fx.harmonic", "\u6CDB\u97F3");
        zh.put("fx.bend", "\u63A8\u5F26");
        zh.put("fx.grace", "\u501A\u97F3");
        zh.put("fx.trillTrem", "\u98A4\u97F3 / \u8F6E\u62E8");
        zh.put("fx.pickStroke", "\u62E8\u7247\u65B9\u5411");
        zh.put("fx.arpeggio", "\u626B\u5F26\u7436\u97F3");
        zh.put("fx.pickUp", "\u2191 \u4E0A\u62E8");
        zh.put("fx.pickDown", "\u2193 \u4E0B\u62E8");
        zh.put("fx.down", "\u4E0B\u626B");
        zh.put("fx.up", "\u4E0A\u626B");
        zh.put("fx.none", "\u65E0");
        zh.put("fx.clear", "\u6E05\u9664");
        zh.put("fx.hammer", "\u51FB\u52FE\u5F26");
        zh.put("fx.slide", "\u6ED1\u97F3");
        zh.put("fx.bendLabel", "\u63A8\u5F26");
        zh.put("fx.trill1", "\u98A4\u97F3 +1");
        zh.put("fx.trill2", "\u98A4\u97F3 +2");
        zh.put("fx.trem8", "\u516B\u5206\u8F6E\u62E8");
        zh.put("fx.trem16", "\u5341\u516D\u5206\u8F6E\u62E8");
        zh.put("fx.diveBar", "\u6447\u628A\u4E0B\u538B");
        zh.put("fx.measureOf", "\u7B2C");
        zh.put("fx.of", "\u5C0F\u8282 / \u5171");
        zh.put("fx.applyToEnd", "\u4F5C\u7528\u57DF: \u81F3\u66F2\u5C3E");
        zh.put("fx.applyMeasureOnly", "\u4F5C\u7528\u57DF: \u4EC5\u5F53\u524D\u5C0F\u8282");
        zh.put("fx.tempo", "\u901F\u5EA6");
        zh.put("fx.timeSig", "\u62CD\u53F7");
        zh.put("fx.keySig", "\u8C03\u53F7");
        zh.put("fx.clef", "\u8C31\u53F7");
        zh.put("fx.repeats", "\u53CD\u590D\u8BB0\u53F7");
        zh.put("fx.repeatOpen", "||: \u53CD\u590D\u5F00\u59CB");
        zh.put("fx.repeatClose", ":|| \u53CD\u590D\u7ED3\u675F");
        zh.put("fx.marker", "\u6BB5\u843D\u6807\u8BB0");
        zh.put("fx.markerPlaceholder", "\u8F93\u5165\u6BB5\u843D\u6807\u9898");
        zh.put("fx.set", "\u8BBE\u7F6E");
        zh.put("fx.transpose", "\u79FB\u8C03");
        zh.put("fx.scopeTrack", "\u5F53\u524D\u97F3\u8F68");
        zh.put("fx.scopeAll", "\u5168\u90E8\u97F3\u8F68");
        zh.put("fx.clef.treble", "\u9AD8\u97F3\u8C31\u53F7");
        zh.put("fx.clef.bass", "\u4F4E\u97F3\u8C31\u53F7");
        zh.put("fx.clef.tenor", "\u6B21\u4E2D\u97F3\u8C31\u53F7");
        zh.put("fx.clef.alto", "\u4E2D\u97F3\u8C31\u53F7");

        // Boolean effects
        zh.put("fx.bool.vibrato", "\u63C9\u5F26");
        zh.put("fx.bool.hammer", "\u51FB\u5F26 / \u52FE\u5F26");
        zh.put("fx.bool.slide", "\u6ED1\u97F3");
        zh.put("fx.bool.palmMute", "\u95F7\u97F3 P.M.");
        zh.put("fx.bool.ghost", "\u5E7D\u7075\u97F3");
        zh.put("fx.bool.dead", "\u5236\u97F3 (X)");
        zh.put("fx.bool.letRing", "\u5EF6\u7559\u97F3 L.R.");
        zh.put("fx.bool.staccato", "\u987F\u97F3");
        zh.put("fx.bool.accent", "\u91CD\u97F3");
        zh.put("fx.bool.heavyAccent", "\u7279\u91CD\u97F3");
        zh.put("fx.bool.tapping", "\u70B9\u5F26");
        zh.put("fx.bool.slapping", "\u51FB\u5F26 Slap");
        zh.put("fx.bool.popping", "\u52FE\u5F26 Pop");
        zh.put("fx.bool.fadeIn", "\u6E10\u5F3A\u8FDB\u5165");

        // LlmAssistantPanel
        zh.put("ai.title", "AI \u7F16\u66F2\u52A9\u624B");
        zh.put("ai.ready", "\u5C31\u7EEA");
        zh.put("ai.connecting", "\u8FDE\u63A5\u4E2D...");
        zh.put("ai.cancelling", "\u6B63\u5728\u53D6\u6D88...");
        zh.put("ai.clear", "\u6E05\u7A7A");
        zh.put("ai.you", "\u6211");
        zh.put("ai.toolsPrefix", "\u8C03\u7528\u5DE5\u5177");
        zh.put("ai.configureKey", "\u914D\u7F6E API \u5BC6\u94A5");
        zh.put("ai.welcomeTitle", "ChordCraft AI \u667A\u80FD\u7F16\u66F2");
        zh.put("ai.welcomeDesc", "\u8F93\u5165\u81EA\u7136\u8BED\u8A00\u6307\u4EE4\uFF0C\u5373\u53EF\u751F\u6210\u6307\u5F39\u524D\u594F\u3001\u7F16\u914D\u548C\u5F26\u8FDB\u884C\u3001\u521B\u4F5C Riff\u3001\u4FEE\u6539\u901F\u5EA6/\u6BB5\u843D\u6807\u8BB0\u6216\u68C0\u67E5\u516D\u7EBF\u8C31\u3002\u6240\u6709 AI \u4FEE\u6539\u5747\u652F\u6301\u4E00\u952E\u64A4\u9500\u3002");
        zh.put("ai.inputPlaceholder", "\u8BA9 AI \u5E2E\u4F60\u7F16\u66F2\u3001\u914D\u548C\u5F26\u6216\u5206\u6790\u4E50\u8C31...");
        zh.put("ai.send", "\u53D1\u9001");
        zh.put("ai.stop", "\u505C\u6B62");
        zh.put("ai.undoBatch", "\u64A4\u9500 AI \u7F16\u66F2");
        zh.put("ai.rev", "\u7248\u672C");
        zh.put("ai.undo", "\u53EF\u64A4\u9500");
        zh.put("ai.prompt.1", "\u5199\u4E00\u6BB54\u5C0F\u8282 Am \u8C03\u6307\u5F39\u524D\u594F");
        zh.put("ai.prompt.2", "\u6DFB\u52A0 Em-C-G-D \u6C11\u8C23\u5206\u89E3\u548C\u5F26");
        zh.put("ai.prompt.3", "\u5C06\u4E3B\u97F3\u5409\u4ED6\u6574\u4F53\u5347\u9AD82\u4E2A\u534A\u97F3");
        zh.put("ai.prompt.4", "\u68C0\u67E5\u5E76\u603B\u7ED3\u5F53\u524D\u4E50\u8C31\u7ED3\u6784");

        // SettingsPanel
        zh.put("settings.title", "API \u4E0E\u8BBE\u7F6E");
        zh.put("settings.subtitle", "\u914D\u7F6E\u754C\u9762\u8BED\u8A00\u3001OpenAI \u517C\u5BB9\u7F16\u66F2\u5927\u6A21\u578B\u3001\u672C\u5730 MCP \u670D\u52A1\u3001AudioTrack/Gervill \u5408\u6210\u5668\u4E0E\u4E50\u8C31\u6392\u7248\u3002");
        zh.put("settings.langTitle", "\u8BED\u8A00 / Language");
        zh.put("settings.langDesc", "\u5B9E\u65F6\u5207\u6362\u5E94\u7528\u754C\u9762\u8BED\u8A00\u5E76\u81EA\u52A8\u4FDD\u5B58\u5230\u672C\u5730\u504F\u597D\u8BBE\u7F6E\u3002");
        zh.put("settings.llmTitle", "LLM \u667A\u80FD\u7F16\u66F2\u63A5\u53E3");
        zh.put("settings.llmCompat", "OpenAI \u517C\u5BB9\u534F\u8BAE");
        zh.put("settings.baseUrl", "\u63A5\u53E3\u5730\u5740 (Base URL)");
        zh.put("settings.apiKey", "API \u5BC6\u94A5\uFF08\u4EC5\u4FDD\u5B58\u5728\u672C\u5730 SharedPreferences\uFF09");
        zh.put("settings.apiKeyPlaceholder", "sk-...\uFF08\u672C\u5730 Ollama \u53EF\u7559\u7A7A\uFF09");
        zh.put("settings.model", "\u6A21\u578B\u540D\u79F0");
        zh.put("settings.temperature", "\u91C7\u6837\u6E29\u5EA6");
        zh.put("settings.save", "\u4FDD\u5B58\u8BBE\u7F6E");
        zh.put("settings.savedBadge", "\u5DF2\u4FDD\u5B58");
        zh.put("settings.testConn", "\u6D4B\u8BD5\u8FDE\u63A5");
        zh.put("settings.testing", "\u6D4B\u8BD5\u4E2D...");
        zh.put("settings.mcpTitle", "\u672C\u5730 HTTP \u4E0E MCP \u670D\u52A1");
        zh.put("settings.listening", "\u76D1\u542C\u4E2D");
        zh.put("settings.stopped", "\u5DF2\u505C\u6B62");
        zh.put("settings.serverRunning", "\u670D\u52A1\u8FD0\u884C\u4E2D");
        zh.put("settings.serverStopped", "\u670D\u52A1\u5DF2\u505C\u6B62");
        zh.put("settings.requestsServed", "\u5DF2\u5904\u7406\u8BF7\u6C42\u6570");
        zh.put("settings.host", "\u76D1\u542C\u5730\u5740");
        zh.put("settings.port", "\u7AEF\u53E3");
        zh.put("settings.bearer", "Bearer \u4EE4\u724C\uFF08\u53EF\u9009\uFF09");
        zh.put("settings.bearerPlaceholder", "\u672C\u5730\u514D\u5BC6\u8BBF\u95EE\u53EF\u7559\u7A7A");
        zh.put("settings.endpoints", "\u63A5\u53E3\u7AEF\u70B9\uFF08\u70B9\u51FB\u53EF\u9009\u4E2D\u590D\u5236\uFF09");
        zh.put("settings.audioTitle", "\u97F3\u9891\u4E0E\u4E50\u8C31\u663E\u793A");
        zh.put("settings.sf2Ready", "SF2 \u5C31\u7EEA");
        zh.put("settings.fallbackSynth", "\u515C\u5E95\u5408\u6210\u5668");
        zh.put("settings.sf2LoadedDetail", "\u5DF2\u52A0\u8F7D Gervill SF2");
        zh.put("settings.presetsUnit", "\u4E2A\u9884\u7F6E\u97F3\u8272");
        zh.put("settings.fallbackDetail", "AudioTrack \u5408\u6210\u5668\u515C\u5E95");
        zh.put("settings.masterVolume", "\u4E3B\u97F3\u91CF");
        zh.put("settings.metronome", "\u8282\u62CD\u5668");
        zh.put("settings.scoreLayout", "\u4E50\u8C31\u6392\u7248");
        zh.put("settings.layoutVertical", "\u7EB5\u5411\u5206\u9875");
        zh.put("settings.layoutHorizontal", "\u6A2A\u5411\u957F\u5377");
        zh.put("settings.displayLayers", "\u663E\u793A\u56FE\u5C42");
        zh.put("settings.flag.score", "\u4E94\u7EBF\u8C31");
        zh.put("settings.flag.tab", "\u516D\u7EBF\u8C31");
        zh.put("settings.flag.multitrack", "\u591A\u97F3\u8F68\u540C\u5C4F");
        zh.put("settings.flag.compact", "\u7D27\u51D1\u6A21\u5F0F");
        zh.put("settings.flag.chordName", "\u548C\u5F26\u540D\u79F0");
        zh.put("settings.flag.chordDiagram", "\u548C\u5F26\u6307\u6CD5\u56FE");
        zh.put("settings.flag.playhead", "\u64AD\u653E\u5149\u6807\u9AD8\u4EAE");
        zh.put("settings.resetDemo", "\u91CD\u7F6E\u4E3A\u6F14\u793A\u66F2\u76EE");
        zh.put("settings.newEmpty", "\u65B0\u5EFA\u7A7A\u767D\u4E50\u8C31");

        // ScoreCanvas
        zh.put("canvas.emptyScore", "\u5F53\u524D\u4E50\u8C31\u6682\u65E0\u97F3\u8F68\u6216\u5C0F\u8282\u3002");
        zh.put("canvas.zoomReset", "\u91CD\u7F6E\u7F29\u653E");
        ZH_CN_STRINGS = Collections.unmodifiableMap(zh);
    }

    private static volatile AppI18n instance;

    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile String language;
    private volatile int revision = 0;
    private SharedPreferences prefs;

    private AppI18n() {
        this.language = detectSystemLanguage();
    }

    public static AppI18n getInstance() {
        if (instance == null) {
            synchronized (AppI18n.class) {
                if (instance == null) {
                    instance = new AppI18n();
                }
            }
        }
        return instance;
    }

    public static String detectSystemLanguage() {
        try {
            String lang = Locale.getDefault().getLanguage();
            if (lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh")) {
                return LANG_ZH_CN;
            }
        } catch (Throwable ignored) {
            // Fallback to English when system locale is unavailable
        }
        return LANG_EN;
    }

    public static String t(String key) {
        return getInstance().translate(key);
    }

    public static String pick(String enText, String zhText) {
        return getInstance().pickText(enText, zhText);
    }

    public synchronized String init(Context context) {
        if (context == null) {
            return language;
        }
        try {
            Context appCtx = context.getApplicationContext();
            if (appCtx == null) {
                appCtx = context;
            }
            prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String saved = prefs.getString(KEY_LANGUAGE, "");
            if (LANG_ZH_CN.equals(saved) || LANG_EN.equals(saved)) {
                if (!saved.equals(language)) {
                    language = saved;
                    emitChange();
                }
            }
        } catch (Throwable ignored) {
            prefs = null;
        }
        return language;
    }

    public String getLanguage() {
        return language;
    }

    public boolean isZh() {
        return LANG_ZH_CN.equals(language);
    }

    public int getRevision() {
        return revision;
    }

    public String translate(String key) {
        if (key == null) {
            return "";
        }
        if (LANG_ZH_CN.equals(language)) {
            String zhVal = ZH_CN_STRINGS.get(key);
            if (zhVal != null) {
                return zhVal;
            }
        }
        String enVal = EN_STRINGS.get(key);
        return enVal != null ? enVal : key;
    }

    public String pickText(String enText, String zhText) {
        return LANG_ZH_CN.equals(language) ? zhText : enText;
    }

    public void setLanguage(String lang) {
        String normalized = LANG_ZH_CN.equals(lang) ? LANG_ZH_CN : LANG_EN;
        boolean changed;
        synchronized (this) {
            changed = !normalized.equals(this.language);
            if (changed) {
                this.language = normalized;
            }
            if (prefs != null) {
                try {
                    prefs.edit().putString(KEY_LANGUAGE, normalized).apply();
                } catch (Throwable ignored) {
                    // Ignore storage persistence errors cleanly
                }
            }
        }
        if (changed) {
            emitChange();
        }
    }

    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Listener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void emitChange() {
        revision++;
        final String current = this.language;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            notifyListeners(current);
        } else {
            mainHandler.post(() -> notifyListeners(current));
        }
    }

    private void notifyListeners(String current) {
        for (Listener listener : listeners) {
            listener.onLanguageChanged(current);
        }
    }
}
