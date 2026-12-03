package com.chordcraft.android.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGMeasureManager;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.managers.TGTrackManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGChord;
import app.tuxguitar.song.models.TGColor;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMarker;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTempo;
import app.tuxguitar.song.models.TGText;
import app.tuxguitar.song.models.TGTimeSignature;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVelocities;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;

/**
 * Score Composition Tools &amp; OpenAI / MCP Tool Router for ChordCraft Android.
 * Exposes all 18 {@code tuxguitar_*} tools operating on {@link TGSong} / {@link TGSongManager}
 * via a decoupled {@link SongStateAdapter}.
 */
public class ScoreCompositionTools {

    /**
     * Decoupled adapter bridging the composition tools to the host document/undo/UI state.
     */
    public interface SongStateAdapter {
        TGSong getSong();
        void setSong(TGSong song);
        void beginBatch(String label);
        void endBatch();
        void notifySongChanged();
        PlaybackController getPlaybackController();

        default void cancelBatch() {
            endBatch();
        }
    }

    /**
     * Snapshot of current playback state returned by {@link PlaybackController#getStatus()}.
     */
    public static final class PlaybackStatusSnapshot {
        public final String state;
        public final int measureNumber;
        public final int beatIndex;
        public final double speedMultiplier;
        public final boolean metronomeEnabled;
        public final int loopStartMeasure;
        public final int loopEndMeasure;

        public PlaybackStatusSnapshot(
                String state,
                int measureNumber,
                int beatIndex,
                double speedMultiplier,
                boolean metronomeEnabled,
                int loopStartMeasure,
                int loopEndMeasure
        ) {
            this.state = state;
            this.measureNumber = measureNumber;
            this.beatIndex = beatIndex;
            this.speedMultiplier = speedMultiplier;
            this.metronomeEnabled = metronomeEnabled;
            this.loopStartMeasure = loopStartMeasure;
            this.loopEndMeasure = loopEndMeasure;
        }
    }

    /**
     * Decoupled playback controller interface.
     */
    public interface PlaybackController {
        void play();
        void pause();
        void stop();
        void seekToMeasure(int measureNumber);
        void setSpeedMultiplier(double multiplier);
        void setMetronomeEnabled(boolean enabled);
        void setLoopRange(int startMeasure, int endMeasure);
        void clearLoopRange();
        PlaybackStatusSnapshot getStatus();
    }

    /**
     * Structured result returned by every tool execution.
     */
    public static final class ToolExecutionResult {
        public final boolean ok;
        public final String toolName;
        public final String content;
        public final Map<String, Object> data;
        public final String tabPreview;

        public ToolExecutionResult(
                boolean ok,
                String toolName,
                String content,
                Map<String, Object> data,
                String tabPreview
        ) {
            this.ok = ok;
            this.toolName = toolName;
            this.content = content;
            this.data = data;
            this.tabPreview = tabPreview;
        }
    }

    private interface MutatorAction {
        ToolExecutionResult run();
    }

    // ---- Tuning & Instrument Presets ----

    private static final Map<String, int[]> TUNING_PRESETS = createTuningPresets();
    private static final Map<String, Integer> DURATION_TICKS = createDurationTicks();
    private static final Map<String, Integer> DURATION_VALUES = createDurationValues();

    private static Map<String, int[]> createTuningPresets() {
        Map<String, int[]> map = new LinkedHashMap<>();
        map.put("standard_6", new int[]{64, 59, 55, 50, 45, 40});
        map.put("drop_d", new int[]{64, 59, 55, 50, 45, 38});
        map.put("dadgad", new int[]{62, 57, 55, 50, 45, 38});
        map.put("open_d", new int[]{62, 57, 54, 50, 45, 38});
        map.put("open_g", new int[]{62, 59, 55, 50, 43, 38});
        map.put("half_step_down", new int[]{63, 58, 54, 49, 44, 39});
        map.put("bass_4_standard", new int[]{43, 38, 33, 28});
        map.put("bass_5_standard", new int[]{43, 38, 33, 28, 23});
        map.put("7_string_standard", new int[]{64, 59, 55, 50, 45, 40, 35});
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, Integer> createDurationTicks() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("whole", 3840);
        map.put("half", 1920);
        map.put("quarter", 960);
        map.put("eighth", 480);
        map.put("16th", 240);
        map.put("sixteenth", 240);
        map.put("32nd", 120);
        map.put("thirtySecond", 120);
        map.put("thirty_second", 120);
        map.put("64th", 60);
        map.put("sixtyFourth", 60);
        map.put("sixty_fourth", 60);
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, Integer> createDurationValues() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("whole", TGDuration.WHOLE);
        map.put("half", TGDuration.HALF);
        map.put("quarter", TGDuration.QUARTER);
        map.put("eighth", TGDuration.EIGHTH);
        map.put("16th", TGDuration.SIXTEENTH);
        map.put("sixteenth", TGDuration.SIXTEENTH);
        map.put("32nd", TGDuration.THIRTY_SECOND);
        map.put("thirtySecond", TGDuration.THIRTY_SECOND);
        map.put("thirty_second", TGDuration.THIRTY_SECOND);
        map.put("64th", TGDuration.SIXTY_FOURTH);
        map.put("sixtyFourth", TGDuration.SIXTY_FOURTH);
        map.put("sixty_fourth", TGDuration.SIXTY_FOURTH);
        return Collections.unmodifiableMap(map);
    }

    private final SongStateAdapter adapter;
    private final TGSongManager songManager;
    private List<Map<String, Object>> openAiToolsCache;

    public ScoreCompositionTools(SongStateAdapter adapter) {
        this(adapter, new TGSongManager(new TGFactory()));
    }

    public ScoreCompositionTools(SongStateAdapter adapter, TGSongManager songManager) {
        if (adapter == null) {
            throw new IllegalArgumentException("SongStateAdapter must not be null");
        }
        this.adapter = adapter;
        this.songManager = songManager != null ? songManager : new TGSongManager(new TGFactory());
    }

    public SongStateAdapter getAdapter() {
        return adapter;
    }

    public TGSongManager getSongManager() {
        return songManager;
    }

    // ---- Public Tool Router ----

    public ToolExecutionResult executeTool(String toolName, String argsJson) {
        Map<String, Object> args;
        if (argsJson == null || argsJson.trim().isEmpty()) {
            args = new LinkedHashMap<>();
        } else {
            args = SimpleJson.tryParseObject(argsJson);
            if (args == null) {
                return makeError(toolName, "Invalid JSON arguments.");
            }
        }
        return executeTool(toolName, args);
    }

    public ToolExecutionResult executeTool(String toolName, Map<String, Object> args) {
        Map<String, Object> safeArgs = args != null ? args : new LinkedHashMap<>();
        if (toolName == null) {
            return makeError("", "Tool name is required.");
        }
        switch (toolName) {
            case "tuxguitar_get_score_summary":
                return tuxguitarGetScoreSummary();
            case "tuxguitar_read_measures":
                return tuxguitarReadMeasures(safeArgs);
            case "tuxguitar_get_ascii_tab":
                return tuxguitarGetAsciiTab(safeArgs);
            case "tuxguitar_get_chord_info":
                return tuxguitarGetChordInfo(safeArgs);
            case "tuxguitar_list_chords":
                return tuxguitarListChords();
            case "tuxguitar_create_score":
                return tuxguitarCreateScore(safeArgs);
            case "tuxguitar_add_track":
                return tuxguitarAddTrack(safeArgs);
            case "tuxguitar_remove_track":
                return tuxguitarRemoveTrack(safeArgs);
            case "tuxguitar_write_measures":
                return tuxguitarWriteMeasures(safeArgs);
            case "tuxguitar_add_riff":
                return tuxguitarAddRiff(safeArgs);
            case "tuxguitar_add_chord_progression":
                return tuxguitarAddChordProgression(safeArgs);
            case "tuxguitar_transpose":
                return tuxguitarTranspose(safeArgs);
            case "tuxguitar_add_marker":
                return tuxguitarAddMarker(safeArgs);
            case "tuxguitar_set_tempo":
                return tuxguitarSetTempo(safeArgs);
            case "tuxguitar_set_time_signature":
                return tuxguitarSetTimeSignature(safeArgs);
            case "tuxguitar_set_track_mix":
                return tuxguitarSetTrackMix(safeArgs);
            case "tuxguitar_playback_control":
                return tuxguitarPlaybackControl(safeArgs);
            case "tuxguitar_export_ascii":
                return tuxguitarExportAscii(safeArgs);
            default:
                return makeError(toolName, "Unknown tool: " + toolName);
        }
    }

    public List<String> getToolNames() {
        List<Map<String, Object>> defs = getOpenAiToolDefinitions();
        List<String> names = new ArrayList<>(defs.size());
        for (Map<String, Object> def : defs) {
            Map<String, Object> fn = SimpleJson.asMap(def.get("function"));
            if (fn != null) {
                names.add(SimpleJson.getString(fn, "name", ""));
            }
        }
        return names;
    }

    // ---- Batch / Undo Wrapper ----

    private ToolExecutionResult runBatchEdit(String label, String toolName, MutatorAction action) {
        adapter.beginBatch(label);
        ToolExecutionResult result;
        try {
            result = action.run();
        } catch (RuntimeException e) {
            adapter.cancelBatch();
            return makeError(toolName, e.getMessage() != null ? e.getMessage() : "Tool execution error");
        }
        if (!result.ok) {
            adapter.cancelBatch();
            return result;
        }
        adapter.endBatch();
        adapter.notifySongChanged();
        return result;
    }

    // ---- 1. tuxguitar_get_score_summary ----

    private ToolExecutionResult tuxguitarGetScoreSummary() {
        TGSong song = adapter.getSong();
        if (song == null) {
            return makeError("tuxguitar_get_score_summary", "No active song.");
        }
        return makeSuccess("tuxguitar_get_score_summary", buildScoreSummaryDict(song), null);
    }

    // ---- 2. tuxguitar_read_measures ----

    private ToolExecutionResult tuxguitarReadMeasures(Map<String, Object> args) {
        TGSong song = adapter.getSong();
        if (song == null || song.countTracks() == 0) {
            return makeError("tuxguitar_read_measures", "Song has no tracks.");
        }
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        int endMeasure = Math.max(startMeasure, SimpleJson.getInt(args, "end_measure", startMeasure + 3));

        TGTrack track = songManager.getTrack(song, trackNumber);
        if (track == null) {
            return makeError("tuxguitar_read_measures",
                    "Track " + trackNumber + " does not exist (available: 1.." + song.countTracks() + ").");
        }

        int totalM = track.countMeasures();
        int sIdx = Math.max(0, startMeasure - 1);
        int eIdx = Math.min(totalM, endMeasure);

        List<Map<String, Object>> measuresOut = new ArrayList<>();
        for (int i = sIdx; i < eIdx; i++) {
            TGMeasure m = track.getMeasure(i);
            if (m != null) {
                measuresOut.add(serializeMeasure(m));
            }
        }

        List<Integer> tuningArr = new ArrayList<>();
        for (TGString s : track.getStrings()) {
            tuningArr.add(s.getValue());
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("track_number", track.getNumber());
        res.put("track_name", track.getName());
        res.put("tuning", tuningArr);
        res.put("start_measure", startMeasure);
        res.put("end_measure", eIdx);
        res.put("total_measures_in_track", totalM);
        res.put("measures", measuresOut);
        return makeSuccess("tuxguitar_read_measures", res, null);
    }

    // ---- 3. tuxguitar_get_ascii_tab ----

    private ToolExecutionResult tuxguitarGetAsciiTab(Map<String, Object> args) {
        TGSong song = adapter.getSong();
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        Integer endMeasureArg = SimpleJson.getOptionalInt(args, "end_measure");
        int endMeasure = endMeasureArg != null ? endMeasureArg : startMeasure + 3;

        String tab = AsciiTabRenderer.renderAsciiTab(song, trackNumber, startMeasure, endMeasure);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("track_number", trackNumber);
        data.put("start_measure", startMeasure);
        data.put("end_measure", endMeasure);
        data.put("ascii_tab", tab);
        return new ToolExecutionResult(true, "tuxguitar_get_ascii_tab", tab, data, tab);
    }

    // ---- 4. tuxguitar_get_chord_info ----

    private ToolExecutionResult tuxguitarGetChordInfo(Map<String, Object> args) {
        String chordName = SimpleJson.getString(args, "chord_name", "");
        if (chordName.isEmpty()) {
            return makeError("tuxguitar_get_chord_info", "Parameter chord_name is required.");
        }
        ChordsLibrary.ChordVoicing info = ChordsLibrary.getChordInfo(chordName);
        if (info == null) {
            return makeError("tuxguitar_get_chord_info", "Chord '" + chordName + "' not found in chord library.");
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("name", info.name);
        res.put("first_fret", info.firstFret);
        res.put("strings", info.getStringsList());
        res.put("notes", info.notes);
        return makeSuccess("tuxguitar_get_chord_info", res, null);
    }

    // ---- 5. tuxguitar_list_chords ----

    private ToolExecutionResult tuxguitarListChords() {
        List<String> chords = ChordsLibrary.listChords();
        List<String> patterns = ChordsLibrary.listStrumPatterns();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("count", chords.size());
        res.put("chords", chords);
        res.put("strum_patterns", patterns);
        return makeSuccess("tuxguitar_list_chords", res, null);
    }

    // ---- 6. tuxguitar_create_score ----

    private ToolExecutionResult tuxguitarCreateScore(Map<String, Object> args) {
        String title = SimpleJson.getString(args, "title", "New Song");
        String artist = SimpleJson.getString(args, "artist", "AI Composer");
        int tempo = clamp(SimpleJson.getInt(args, "tempo", 120), 20, 320);
        String timeSigStr = SimpleJson.getString(args, "time_signature", "4/4");
        List<Object> rawTracks = SimpleJson.asList(args.get("tracks"));

        return runBatchEdit("AI: Create Score '" + title + "'", "tuxguitar_create_score", () -> {
            TGFactory factory = songManager.getFactory();
            TGSong newSong = factory.newSong();
            newSong.setName(title);
            newSong.setArtist(artist);

            int tsNum = 4;
            int tsDen = 4;
            String[] tsParts = timeSigStr.split("/");
            if (tsParts.length == 2) {
                tsNum = Math.max(1, parseIntOrDefault(tsParts[0], 4));
                tsDen = Math.max(1, parseIntOrDefault(tsParts[1], 4));
            }

            TGMeasureHeader header = factory.newHeader();
            header.setNumber(1);
            header.setStart(TGDuration.QUARTER_TIME);
            header.getTempo().setQuarterValue(tempo);
            header.getTimeSignature().setNumerator(tsNum);
            header.getTimeSignature().getDenominator().setValue(tsDen);
            newSong.addMeasureHeader(header);

            if (rawTracks == null || rawTracks.isEmpty()) {
                addTrackWithPreset(newSong, "Electric Guitar", TUNING_PRESETS.get("standard_6"), 27, 0,
                        newColor(factory, 10, 132, 255));
            } else {
                for (int i = 0; i < rawTracks.size(); i++) {
                    Map<String, Object> tRec = SimpleJson.asMap(rawTracks.get(i));
                    if (tRec == null) {
                        continue;
                    }
                    String tName = SimpleJson.getString(tRec, "name", "Track " + (i + 1));
                    int[] tuningVals = resolveTuningValues(tRec.get("tuning"));
                    int[] instPair = resolveInstrument(tRec.get("instrument"));
                    TGColor color = (i % 2 == 0)
                            ? newColor(factory, 10, 132, 255)
                            : newColor(factory, 255, 159, 10);
                    addTrackWithPreset(newSong, tName, tuningVals, instPair[0], instPair[1], color);
                }
                if (newSong.countTracks() == 0) {
                    addTrackWithPreset(newSong, "Electric Guitar", TUNING_PRESETS.get("standard_6"), 27, 0,
                            newColor(factory, 10, 132, 255));
                }
            }

            adapter.setSong(newSong);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("message", "Created new score '" + title + "' (" + tempo + " BPM, " + tsNum + "/" + tsDen + ")");
            res.put("summary", buildScoreSummaryDict(newSong));
            return makeSuccess("tuxguitar_create_score", res, null);
        });
    }

    // ---- 7. tuxguitar_add_track ----

    private ToolExecutionResult tuxguitarAddTrack(Map<String, Object> args) {
        String name = SimpleJson.getString(args, "name", "");
        if (name.isEmpty()) {
            return makeError("tuxguitar_add_track", "Parameter name is required.");
        }
        int[] tuningVals = resolveTuningValues(args.get("tuning"));
        int[] instPair = resolveInstrument(args.get("instrument"));

        return runBatchEdit("AI: Add Track '" + name + "'", "tuxguitar_add_track", () -> {
            TGSong song = adapter.getSong();
            if (song == null) {
                return makeError("tuxguitar_add_track", "No active song.");
            }
            TGFactory factory = songManager.getFactory();
            if (song.countMeasureHeaders() == 0) {
                TGMeasureHeader h = factory.newHeader();
                h.setNumber(1);
                h.setStart(TGDuration.QUARTER_TIME);
                song.addMeasureHeader(h);
            }
            TGTrack track = addTrackWithPreset(song, name, tuningVals, instPair[0], instPair[1],
                    newColor(factory, 10, 132, 255));

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("message", "Added track '" + track.getName() + "' (track #" + track.getNumber() + ")");
            res.put("track", serializeTrackSummary(song, track));
            return makeSuccess("tuxguitar_add_track", res, null);
        });
    }

    // ---- 8. tuxguitar_remove_track ----

    private ToolExecutionResult tuxguitarRemoveTrack(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 0);
        if (trackNumber < 1) {
            return makeError("tuxguitar_remove_track", "Valid 1-based track_number is required.");
        }

        return runBatchEdit("AI: Remove Track #" + trackNumber, "tuxguitar_remove_track", () -> {
            TGSong song = adapter.getSong();
            if (song == null || song.countTracks() <= 1) {
                return makeError("tuxguitar_remove_track", "Cannot remove the last remaining track.");
            }
            TGTrack target = songManager.getTrack(song, trackNumber);
            if (target == null) {
                return makeError("tuxguitar_remove_track", "Track #" + trackNumber + " not found.");
            }
            songManager.removeTrack(song, trackNumber);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("message", "Removed track #" + trackNumber);
            res.put("remaining_tracks", song.countTracks());
            return makeSuccess("tuxguitar_remove_track", res, null);
        });
    }

    // ---- 9. tuxguitar_write_measures ----

    private ToolExecutionResult tuxguitarWriteMeasures(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        List<Object> measuresData = SimpleJson.asList(args.get("measures_data"));
        if (measuresData == null || measuresData.isEmpty()) {
            return makeError("tuxguitar_write_measures", "measures_data must be a non-empty array of measures.");
        }

        return runBatchEdit(
                "AI: Write Measures " + startMeasure + ".." + (startMeasure + measuresData.size() - 1),
                "tuxguitar_write_measures",
                () -> writeMeasuresInternal(trackNumber, startMeasure, measuresData, "tuxguitar_write_measures")
        );
    }

    // ---- 10. tuxguitar_add_riff ----

    private ToolExecutionResult tuxguitarAddRiff(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        List<Object> notesList = SimpleJson.asList(args.get("notes_list"));
        String defaultDuration = SimpleJson.getString(args, "default_duration", "eighth");

        if (notesList == null || notesList.isEmpty()) {
            return makeError("tuxguitar_add_riff", "notes_list must be a non-empty array.");
        }

        return runBatchEdit("AI: Add Riff at M" + startMeasure, "tuxguitar_add_riff", () -> {
            TGSong song = adapter.getSong();
            if (song == null) {
                return makeError("tuxguitar_add_riff", "No active song.");
            }
            TGTrack track = songManager.getTrack(song, trackNumber);
            if (track == null) {
                return makeError("tuxguitar_add_riff", "Track " + trackNumber + " not found.");
            }

            TGMeasureHeader refHeader = songManager.getMeasureHeader(song, startMeasure);
            if (refHeader == null && song.countMeasureHeaders() > 0) {
                refHeader = song.getMeasureHeader(0);
            }
            int tsNum = refHeader != null ? refHeader.getTimeSignature().getNumerator() : 4;
            int tsDen = refHeader != null ? refHeader.getTimeSignature().getDenominator().getValue() : 4;
            int ticksPerMeasure = Math.max(240, (3840 * tsNum) / tsDen);

            List<Object> measuresData = new ArrayList<>();
            List<Object> currentBeats = new ArrayList<>();
            int currentTicks = 0;

            for (Object rawItem : notesList) {
                Map<String, Object> item = SimpleJson.asMap(rawItem);
                if (item == null) {
                    continue;
                }
                String dur = SimpleJson.getString(item, "duration", defaultDuration);
                boolean dotted = SimpleJson.getBoolean(item, "dotted", false);
                int durTicks = durationNameToTicks(dur, dotted);

                if (currentTicks + durTicks > ticksPerMeasure && !currentBeats.isEmpty()) {
                    Map<String, Object> mObj = new LinkedHashMap<>();
                    mObj.put("beats", currentBeats);
                    measuresData.add(mObj);
                    currentBeats = new ArrayList<>();
                    currentTicks = 0;
                }

                Map<String, Object> beatObj = new LinkedHashMap<>();
                beatObj.put("duration", dur);
                beatObj.put("dotted", dotted);
                if (item.get("text") instanceof String) {
                    beatObj.put("text", item.get("text"));
                }
                List<Object> multiNotes = SimpleJson.asList(item.get("notes"));
                if (multiNotes != null && !multiNotes.isEmpty()) {
                    beatObj.put("notes", multiNotes);
                } else if (Boolean.TRUE.equals(SimpleJson.getOptionalBoolean(item, "rest"))
                        || SimpleJson.getInt(item, "fret", 0) < -1) {
                    beatObj.put("notes", new ArrayList<>());
                } else {
                    beatObj.put("notes", Collections.singletonList(item));
                }
                currentBeats.add(beatObj);
                currentTicks += durTicks;
            }

            if (!currentBeats.isEmpty()) {
                Map<String, Object> mObj = new LinkedHashMap<>();
                mObj.put("beats", currentBeats);
                measuresData.add(mObj);
            }

            return writeMeasuresInternal(trackNumber, startMeasure, measuresData, "tuxguitar_add_riff");
        });
    }

    // ---- 11. tuxguitar_add_chord_progression ----

    private ToolExecutionResult tuxguitarAddChordProgression(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        List<String> progression = SimpleJson.getStringList(args, "progression");
        String strumPatternName = SimpleJson.getString(args, "strum_pattern", "down_down_up_down_up");

        if (progression.isEmpty()) {
            return makeError("tuxguitar_add_chord_progression", "progression must be a non-empty list of chord names.");
        }

        return runBatchEdit(
                "AI: Add Chord Progression (" + String.join("-", progression) + ")",
                "tuxguitar_add_chord_progression",
                () -> {
                    TGSong song = adapter.getSong();
                    if (song == null) {
                        return makeError("tuxguitar_add_chord_progression", "No active song.");
                    }
                    TGTrack track = songManager.getTrack(song, trackNumber);
                    if (track == null) {
                        return makeError("tuxguitar_add_chord_progression", "Track " + trackNumber + " not found.");
                    }

                    List<ChordsLibrary.StrumStep> pattern = ChordsLibrary.getStrumPattern(strumPatternName);
                    int maxStrings = Math.max(1, track.stringCount());
                    List<Object> measuresData = new ArrayList<>();

                    for (String chName : progression) {
                        ChordsLibrary.ChordVoicing found = ChordsLibrary.getChordInfo(chName);
                        ChordsLibrary.ChordVoicing voicing = found != null
                                ? found
                                : new ChordsLibrary.ChordVoicing(chName, 1, new int[]{0, 0, 0, 0, 0, 0}, Collections.emptyList());

                        List<Object> chordBeats = new ArrayList<>();
                        for (int sIdx = 0; sIdx < pattern.size(); sIdx++) {
                            ChordsLibrary.StrumStep step = pattern.get(sIdx);
                            List<ChordsLibrary.ChordStepNote> stepNotes =
                                    ChordsLibrary.resolvePatternStepNotes(voicing, step, maxStrings);

                            List<Object> noteRecords = new ArrayList<>();
                            for (ChordsLibrary.ChordStepNote sn : stepNotes) {
                                Map<String, Object> noteRec = new LinkedHashMap<>();
                                noteRec.put("string", sn.stringNumber);
                                noteRec.put("fret", sn.fret);
                                noteRec.put("palmMute", sn.palmMute);
                                if (step.arpeggioRole != null) {
                                    noteRec.put("letRing", true);
                                }
                                noteRecords.add(noteRec);
                            }

                            Map<String, Object> beatRec = new LinkedHashMap<>();
                            beatRec.put("duration", step.duration);
                            beatRec.put("notes", noteRecords);
                            if (sIdx == 0) {
                                Map<String, Object> chordRec = new LinkedHashMap<>();
                                chordRec.put("name", voicing.name);
                                chordRec.put("first_fret", voicing.firstFret);
                                chordRec.put("strings", voicing.getStringsList());
                                beatRec.put("chord", chordRec);
                            }
                            if (step.stroke != null) {
                                beatRec.put("stroke", step.stroke);
                            }
                            chordBeats.add(beatRec);
                        }

                        Map<String, Object> measureRec = new LinkedHashMap<>();
                        measureRec.put("marker", chName);
                        measureRec.put("beats", chordBeats);
                        measuresData.add(measureRec);
                    }

                    return writeMeasuresInternal(trackNumber, startMeasure, measuresData, "tuxguitar_add_chord_progression");
                }
        );
    }

    // ---- 12. tuxguitar_transpose ----

    private ToolExecutionResult tuxguitarTranspose(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 0);
        int semitones = SimpleJson.getInt(args, "semitones", 2);
        boolean tryKeepString = SimpleJson.getBoolean(args, "try_keep_string", true);
        boolean applyToChords = SimpleJson.getBoolean(args, "apply_to_chords", true);

        if (semitones == 0) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("semitones", 0);
            res.put("message", "No transposition applied (0 semitones).");
            return makeSuccess("tuxguitar_transpose", res, null);
        }

        return runBatchEdit(
                "AI: Transpose " + (semitones > 0 ? "+" : "") + semitones + " semitones",
                "tuxguitar_transpose",
                () -> {
                    TGSong song = adapter.getSong();
                    if (song == null || song.countTracks() == 0) {
                        return makeError("tuxguitar_transpose", "Song has no tracks.");
                    }
                    TGTrackManager tm = songManager.getTrackManager();
                    if (trackNumber > 0) {
                        TGTrack target = songManager.getTrack(song, trackNumber);
                        if (target == null) {
                            return makeError("tuxguitar_transpose", "Track " + trackNumber + " not found.");
                        }
                        tm.transposeNotes(target, semitones, tryKeepString, applyToChords, -1);
                    } else {
                        for (int i = 0; i < song.countTracks(); i++) {
                            TGTrack trk = song.getTrack(i);
                            if (!trk.isPercussion()) {
                                tm.transposeNotes(trk, semitones, tryKeepString, applyToChords, -1);
                            }
                        }
                    }

                    int previewTrack = trackNumber > 0 ? trackNumber : 1;
                    int endM = Math.min(4, song.countMeasureHeaders());
                    String tabPreview = AsciiTabRenderer.renderAsciiTab(song, previewTrack, 1, endM);
                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("success", true);
                    res.put("semitones", semitones);
                    res.put("track_number", trackNumber);
                    res.put("tab_preview", tabPreview);
                    return makeSuccess("tuxguitar_transpose", res, tabPreview);
                }
        );
    }

    // ---- 13. tuxguitar_add_marker ----

    private ToolExecutionResult tuxguitarAddMarker(Map<String, Object> args) {
        int measureNumber = Math.max(1, SimpleJson.getInt(args, "measure_number", 1));
        String title = SimpleJson.getString(args, "title", "");
        if (title.isEmpty()) {
            return makeError("tuxguitar_add_marker", "Parameter title is required.");
        }

        return runBatchEdit("AI: Add Marker '" + title + "' at M" + measureNumber, "tuxguitar_add_marker", () -> {
            TGSong song = adapter.getSong();
            if (song == null) {
                return makeError("tuxguitar_add_marker", "No active song.");
            }
            ensureMeasureCount(song, measureNumber);
            TGMarker marker = songManager.updateMarker(
                    song,
                    measureNumber,
                    title,
                    newColor(songManager.getFactory(), 255, 159, 10)
            );
            if (marker == null) {
                return makeError("tuxguitar_add_marker", "Failed to set marker at measure " + measureNumber + ".");
            }
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("measure_number", measureNumber);
            res.put("title", title);
            res.put("message", "Added marker '" + title + "' at measure " + measureNumber + ".");
            return makeSuccess("tuxguitar_add_marker", res, null);
        });
    }

    // ---- 14. tuxguitar_set_tempo ----

    private ToolExecutionResult tuxguitarSetTempo(Map<String, Object> args) {
        int measureNumber = Math.max(1, SimpleJson.getInt(args, "measure_number", 1));
        int tempoBpm = clamp(SimpleJson.getInt(args, "tempo", 120), 20, 320);
        boolean applyToEnd = SimpleJson.getBoolean(args, "apply_to_end", true);

        return runBatchEdit("AI: Set Tempo " + tempoBpm + " BPM at M" + measureNumber, "tuxguitar_set_tempo", () -> {
            TGSong song = adapter.getSong();
            if (song == null) {
                return makeError("tuxguitar_set_tempo", "No active song.");
            }
            ensureMeasureCount(song, measureNumber);
            TGMeasureHeader header = songManager.getMeasureHeader(song, measureNumber);
            if (header == null) {
                return makeError("tuxguitar_set_tempo", "Measure " + measureNumber + " not found.");
            }
            TGTempo tempo = songManager.getFactory().newTempo();
            tempo.setQuarterValue(tempoBpm);
            songManager.changeTempos(song, header, tempo, applyToEnd);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("measure_number", measureNumber);
            res.put("tempo", tempoBpm);
            res.put("apply_to_end", applyToEnd);
            res.put("message", "Set tempo to " + tempoBpm + " BPM at measure " + measureNumber + ".");
            return makeSuccess("tuxguitar_set_tempo", res, null);
        });
    }

    // ---- 15. tuxguitar_set_time_signature ----

    private ToolExecutionResult tuxguitarSetTimeSignature(Map<String, Object> args) {
        int measureNumber = Math.max(1, SimpleJson.getInt(args, "measure_number", 1));
        int numerator = clamp(SimpleJson.getInt(args, "numerator", 4), 1, 32);
        int denominator = clamp(SimpleJson.getInt(args, "denominator", 4), 1, 64);
        boolean applyToEnd = SimpleJson.getBoolean(args, "apply_to_end", true);

        return runBatchEdit(
                "AI: Set Time Signature " + numerator + "/" + denominator + " at M" + measureNumber,
                "tuxguitar_set_time_signature",
                () -> {
                    TGSong song = adapter.getSong();
                    if (song == null) {
                        return makeError("tuxguitar_set_time_signature", "No active song.");
                    }
                    ensureMeasureCount(song, measureNumber);
                    TGMeasureHeader header = songManager.getMeasureHeader(song, measureNumber);
                    if (header == null) {
                        return makeError("tuxguitar_set_time_signature", "Measure " + measureNumber + " not found.");
                    }
                    TGTimeSignature ts = songManager.getFactory().newTimeSignature();
                    ts.setNumerator(numerator);
                    ts.getDenominator().setValue(denominator);
                    songManager.changeTimeSignature(song, header, ts, applyToEnd);

                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("success", true);
                    res.put("measure_number", measureNumber);
                    res.put("time_signature", numerator + "/" + denominator);
                    res.put("apply_to_end", applyToEnd);
                    res.put("message", "Set time signature to " + numerator + "/" + denominator + " at measure " + measureNumber + ".");
                    return makeSuccess("tuxguitar_set_time_signature", res, null);
                }
        );
    }

    // ---- 16. tuxguitar_set_track_mix ----

    private ToolExecutionResult tuxguitarSetTrackMix(Map<String, Object> args) {
        int trackNumber = SimpleJson.getInt(args, "track_number", 1);

        return runBatchEdit("AI: Update Track #" + trackNumber + " Mix", "tuxguitar_set_track_mix", () -> {
            TGSong song = adapter.getSong();
            if (song == null) {
                return makeError("tuxguitar_set_track_mix", "No active song.");
            }
            TGTrackManager tm = songManager.getTrackManager();
            TGTrack track = songManager.getTrack(song, trackNumber);
            if (track == null) {
                return makeError("tuxguitar_set_track_mix", "Track " + trackNumber + " not found.");
            }

            String newName = SimpleJson.getString(args, "name", "");
            if (!newName.isEmpty()) {
                track.setName(newName);
            }
            Boolean muteVal = SimpleJson.getOptionalBoolean(args, "mute");
            if (muteVal != null) {
                tm.changeMute(track, muteVal);
            }
            Boolean soloVal = SimpleJson.getOptionalBoolean(args, "solo");
            if (soloVal != null) {
                tm.changeSolo(track, soloVal);
            }
            Integer capoVal = SimpleJson.getOptionalInt(args, "capo");
            if (capoVal != null) {
                tm.changeOffset(track, capoVal);
            }

            TGChannel channel = songManager.getChannel(song, track.getChannelId());
            if (channel == null) {
                channel = songManager.addChannel(song);
                track.setChannelId(channel.getChannelId());
            }

            Object instProp = args.get("instrument");
            Integer progVal = SimpleJson.getOptionalInt(args, "program");
            Integer bankVal = SimpleJson.getOptionalInt(args, "bank");
            if (instProp != null) {
                int[] pair = resolveInstrument(instProp);
                channel.setProgram((short) pair[0]);
                channel.setBank((short) (bankVal != null ? bankVal : pair[1]));
            } else if (progVal != null) {
                channel.setProgram((short) clamp(progVal, 0, 127));
                if (bankVal != null) {
                    channel.setBank((short) bankVal.intValue());
                }
            } else if (bankVal != null) {
                channel.setBank((short) bankVal.intValue());
            }

            Integer volumeVal = SimpleJson.getOptionalInt(args, "volume");
            if (volumeVal != null) {
                channel.setVolume((short) clamp(volumeVal, 0, 127));
            }
            Integer balanceVal = SimpleJson.getOptionalInt(args, "balance");
            if (balanceVal != null) {
                channel.setBalance((short) clamp(balanceVal, 0, 127));
            }
            Integer reverbVal = SimpleJson.getOptionalInt(args, "reverb");
            if (reverbVal != null) {
                channel.setReverb((short) clamp(reverbVal, 0, 127));
            }
            Integer chorusVal = SimpleJson.getOptionalInt(args, "chorus");
            if (chorusVal != null) {
                channel.setChorus((short) clamp(chorusVal, 0, 127));
            }

            Map<String, Object> chInfo = new LinkedHashMap<>();
            chInfo.put("channel_id", channel.getChannelId());
            chInfo.put("program", (int) channel.getProgram());
            chInfo.put("bank", (int) channel.getBank());
            chInfo.put("volume", (int) channel.getVolume());
            chInfo.put("balance", (int) channel.getBalance());
            chInfo.put("reverb", (int) channel.getReverb());
            chInfo.put("chorus", (int) channel.getChorus());

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("track", serializeTrackSummary(song, track));
            res.put("channel", chInfo);
            return makeSuccess("tuxguitar_set_track_mix", res, null);
        });
    }

    // ---- 17. tuxguitar_playback_control ----

    private ToolExecutionResult tuxguitarPlaybackControl(Map<String, Object> args) {
        String action = SimpleJson.getString(args, "action", "status").toLowerCase(Locale.ROOT);
        PlaybackController ctrl = adapter.getPlaybackController();

        if (ctrl == null) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("success", true);
            res.put("action", action);
            res.put("controller_attached", false);
            res.put("is_playing", false);
            res.put("measure_number", Math.max(1, SimpleJson.getInt(args, "measure_number", 1)));
            res.put("beat_index", 0);
            res.put("message", "Playback controller not attached.");
            return makeSuccess("tuxguitar_playback_control", res, null);
        }

        switch (action) {
            case "play":
                ctrl.play();
                break;
            case "pause":
                ctrl.pause();
                break;
            case "stop":
                ctrl.stop();
                break;
            case "seek": {
                int mNum = Math.max(1, SimpleJson.getInt(args, "measure_number", 1));
                ctrl.seekToMeasure(mNum);
                break;
            }
            case "set_speed": {
                double speed = Math.max(0.25, Math.min(2.0, SimpleJson.getDouble(args, "speed", 1.0)));
                ctrl.setSpeedMultiplier(speed);
                break;
            }
            case "set_metronome": {
                boolean enabled = SimpleJson.getBoolean(args, "metronome", true);
                ctrl.setMetronomeEnabled(enabled);
                break;
            }
            case "set_loop": {
                int startM = Math.max(1, SimpleJson.getInt(args, "measure_number", 1));
                int endM = Math.max(startM, SimpleJson.getInt(args, "end_measure", startM));
                ctrl.setLoopRange(startM, endM);
                break;
            }
            case "clear_loop":
                ctrl.clearLoopRange();
                break;
            case "status":
                break;
            default:
                return makeError("tuxguitar_playback_control", "Unsupported playback action: " + action);
        }

        PlaybackStatusSnapshot snap = ctrl.getStatus();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("action", action);
        res.put("controller_attached", true);
        res.put("state", snap.state);
        res.put("measure_number", snap.measureNumber);
        res.put("beat_index", snap.beatIndex);
        res.put("speed_multiplier", snap.speedMultiplier);
        res.put("metronome_enabled", snap.metronomeEnabled);
        res.put("loop_start_measure", snap.loopStartMeasure);
        res.put("loop_end_measure", snap.loopEndMeasure);
        return makeSuccess("tuxguitar_playback_control", res, null);
    }

    // ---- 18. tuxguitar_export_ascii ----

    private ToolExecutionResult tuxguitarExportAscii(Map<String, Object> args) {
        TGSong song = adapter.getSong();
        int trackNumber = SimpleJson.getInt(args, "track_number", 0);
        int startMeasure = Math.max(1, SimpleJson.getInt(args, "start_measure", 1));
        Integer endMeasure = SimpleJson.getOptionalInt(args, "end_measure");

        String ascii = trackNumber <= 0
                ? AsciiTabRenderer.renderAllTracksAsciiTab(song, startMeasure, endMeasure, 2)
                : AsciiTabRenderer.renderAsciiTab(song, trackNumber, startMeasure, endMeasure, 2);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("track_number", trackNumber);
        res.put("start_measure", startMeasure);
        res.put("end_measure", endMeasure != null ? endMeasure : (song != null ? song.countMeasureHeaders() : 0));
        res.put("ascii_tab", ascii);
        return makeSuccess("tuxguitar_export_ascii", res, ascii);
    }

    // ---- Shared Song Writing & Helper Methods ----

    private void ensureMeasureCount(TGSong song, int targetCount) {
        if (song.countMeasureHeaders() == 0) {
            TGFactory factory = songManager.getFactory();
            TGMeasureHeader h = factory.newHeader();
            h.setNumber(1);
            h.setStart(TGDuration.QUARTER_TIME);
            song.addMeasureHeader(h);
            for (int i = 0; i < song.countTracks(); i++) {
                song.getTrack(i).addMeasure(factory.newMeasure(h));
            }
        }
        while (song.countMeasureHeaders() < targetCount) {
            songManager.addNewMeasureBeforeEnd(song);
        }
    }

    private TGTrack addTrackWithPreset(
            TGSong song,
            String name,
            int[] tuningValues,
            int program,
            int bank,
            TGColor color
    ) {
        TGFactory factory = songManager.getFactory();
        TGChannel channel = songManager.addChannel(song);
        channel.setProgram((short) clamp(program, 0, 127));
        channel.setBank((short) bank);
        channel.setName(name);

        TGTrack track = factory.newTrack();
        track.setNumber(songManager.getNextTrackNumber(song));
        track.setName(name);
        track.setChannelId(channel.getChannelId());
        track.getColor().copyFrom(color);

        int[] tuning = tuningValues != null && tuningValues.length > 0
                ? tuningValues
                : TUNING_PRESETS.get("standard_6");
        List<TGString> strings = new ArrayList<>(tuning.length);
        for (int i = 0; i < tuning.length; i++) {
            TGString s = factory.newString();
            s.setNumber(i + 1);
            s.setValue(tuning[i]);
            strings.add(s);
        }
        track.setStrings(strings);

        for (int i = 0; i < song.countMeasureHeaders(); i++) {
            TGMeasureHeader header = song.getMeasureHeader(i);
            TGMeasure m = factory.newMeasure(header);
            songManager.getMeasureManager().autoCompleteSilences(m);
            track.addMeasure(m);
        }

        songManager.addTrack(song, track);
        return track;
    }

    private ToolExecutionResult writeMeasuresInternal(
            int trackNumber,
            int startMeasure,
            List<Object> measuresData,
            String toolName
    ) {
        TGSong song = adapter.getSong();
        if (song == null || song.countTracks() == 0) {
            return makeError(toolName, "Song has no tracks.");
        }
        TGTrack targetTrack = songManager.getTrack(song, trackNumber);
        if (targetTrack == null) {
            return makeError(toolName,
                    "Track " + trackNumber + " not found (available: 1.." + song.countTracks() + ").");
        }

        int neededMeasures = startMeasure + measuresData.size() - 1;
        ensureMeasureCount(song, neededMeasures);

        TGFactory factory = songManager.getFactory();
        TGMeasureManager mm = songManager.getMeasureManager();

        for (int offset = 0; offset < measuresData.size(); offset++) {
            Map<String, Object> mRec = SimpleJson.asMap(measuresData.get(offset));
            if (mRec == null) {
                continue;
            }
            int mNum = startMeasure + offset;
            TGMeasureHeader header = songManager.getMeasureHeader(song, mNum);
            TGMeasure measure = targetTrack.getMeasure(mNum - 1);
            if (header == null || measure == null) {
                continue;
            }

            Object tsObj = mRec.get("time_signature");
            if (tsObj instanceof String) {
                String[] parts = ((String) tsObj).split("/");
                if (parts.length == 2) {
                    int num = parseIntOrDefault(parts[0], -1);
                    int den = parseIntOrDefault(parts[1], -1);
                    if (num > 0 && den > 0) {
                        header.getTimeSignature().setNumerator(num);
                        header.getTimeSignature().getDenominator().setValue(den);
                    }
                }
            }

            Integer tempoVal = SimpleJson.getOptionalInt(mRec, "tempo");
            if (tempoVal != null && tempoVal > 0) {
                header.getTempo().setQuarterValue(clamp(tempoVal, 20, 320));
            }

            String markerTitle = SimpleJson.getString(mRec, "marker", "");
            if (!markerTitle.isEmpty()) {
                songManager.updateMarker(song, mNum, markerTitle, newColor(factory, 255, 159, 10));
            }

            measure.clear();
            List<Object> rawBeats = SimpleJson.asList(mRec.get("beats"));
            long cursorPrecise = header.getPreciseStart();

            if (rawBeats != null) {
                for (Object rawBeat : rawBeats) {
                    Map<String, Object> bRec = SimpleJson.asMap(rawBeat);
                    if (bRec == null) {
                        continue;
                    }
                    String durName = SimpleJson.getString(bRec, "duration", "quarter");
                    boolean dotted = SimpleJson.getBoolean(bRec, "dotted", false);
                    boolean doubleDotted = SimpleJson.getBoolean(bRec, "doubleDotted", false);

                    TGBeat beat = factory.newBeat();
                    beat.setPreciseStart(cursorPrecise);

                    TGVoice voice = beat.getVoice(0);
                    voice.setEmpty(false);
                    voice.getDuration().setValue(durationNameToValue(durName));
                    voice.getDuration().setDotted(dotted);
                    voice.getDuration().setDoubleDotted(doubleDotted);

                    int tupletEnters = SimpleJson.getInt(bRec, "tuplet_enters", 1);
                    int tupletTimes = SimpleJson.getInt(bRec, "tuplet_times", 1);
                    Object tupletObj = bRec.get("tuplet");
                    if (tupletObj instanceof String) {
                        String tupletStr = (String) tupletObj;
                        if ("3:2".equals(tupletStr) || "triplet".equals(tupletStr)) {
                            tupletEnters = 3;
                            tupletTimes = 2;
                        } else if (tupletStr.indexOf(':') > 0) {
                            String[] tParts = tupletStr.split(":");
                            int eVal = parseIntOrDefault(tParts[0], -1);
                            int tVal = parseIntOrDefault(tParts[1], -1);
                            if (eVal > 0 && tVal > 0) {
                                tupletEnters = eVal;
                                tupletTimes = tVal;
                            }
                        }
                    }
                    voice.getDuration().getDivision().setEnters(tupletEnters);
                    voice.getDuration().getDivision().setTimes(tupletTimes);

                    Object chordProp = bRec.get("chord");
                    if (chordProp instanceof String) {
                        ChordsLibrary.ChordVoicing foundChord = ChordsLibrary.getChordInfo((String) chordProp);
                        if (foundChord != null) {
                            beat.setChord(buildTGChord(factory, foundChord.name, foundChord.firstFret, foundChord.strings));
                        }
                    } else {
                        Map<String, Object> chordObj = SimpleJson.asMap(chordProp);
                        if (chordObj != null) {
                            String cName = SimpleJson.getString(chordObj, "name", "");
                            int cFirst = SimpleJson.getInt(chordObj, "first_fret", 1);
                            List<Integer> cStringsList = SimpleJson.getIntList(chordObj, "strings");
                            int[] cStrings = new int[cStringsList.size()];
                            for (int i = 0; i < cStringsList.size(); i++) {
                                cStrings[i] = cStringsList.get(i);
                            }
                            beat.setChord(buildTGChord(factory, cName, cFirst, cStrings));
                        }
                    }

                    String textStr = SimpleJson.getString(bRec, "text", "");
                    if (!textStr.isEmpty()) {
                        TGText txt = factory.newText();
                        txt.setValue(textStr);
                        beat.setText(txt);
                    }

                    String strokeStr = SimpleJson.getString(bRec, "stroke", "");
                    if ("down".equals(strokeStr)) {
                        beat.getStroke().setDirection(TGStroke.STROKE_DOWN);
                        beat.getStroke().setValue(TGDuration.SIXTEENTH);
                    } else if ("up".equals(strokeStr)) {
                        beat.getStroke().setDirection(TGStroke.STROKE_UP);
                        beat.getStroke().setValue(TGDuration.SIXTEENTH);
                    }

                    List<Object> rawNotes = SimpleJson.asList(bRec.get("notes"));
                    if (rawNotes != null) {
                        for (Object rawNote : rawNotes) {
                            Map<String, Object> nRec = SimpleJson.asMap(rawNote);
                            if (nRec == null) {
                                continue;
                            }
                            int sNum = clamp(SimpleJson.getInt(nRec, "string", 1), 1, Math.max(1, targetTrack.stringCount()));
                            int rawFret = SimpleJson.getInt(nRec, "fret", 0);
                            boolean isDeadFret = rawFret < 0;
                            int fretVal = isDeadFret ? 0 : Math.min(targetTrack.getMaxFret(), rawFret);
                            int velVal = clamp(SimpleJson.getInt(nRec, "velocity", TGVelocities.DEFAULT),
                                    TGVelocities.MIN_VELOCITY, 127);

                            TGNote note = factory.newNote();
                            note.setValue(fretVal);
                            note.setString(sNum);
                            note.setVelocity(velVal);
                            note.setTiedNote(SimpleJson.getBoolean(nRec, "tiedNote", false));
                            applyNoteEffects(factory, note, nRec, isDeadFret);
                            voice.addNote(note);
                        }
                    }

                    measure.addBeat(beat);
                    cursorPrecise += voice.getDuration().getPreciseTime();
                }
            }

            if (!mm.isMeasureDurationValid(measure)) {
                mm.autoCompleteSilences(measure);
            }
        }

        updateMeasureStarts(song);
        String tabPreview = AsciiTabRenderer.renderAsciiTab(song, trackNumber, startMeasure, neededMeasures);
        Map<String, Object> resultData = new LinkedHashMap<>();
        resultData.put("success", true);
        resultData.put("track_number", trackNumber);
        resultData.put("start_measure", startMeasure);
        resultData.put("end_measure", neededMeasures);
        resultData.put("total_measures", song.countMeasureHeaders());
        resultData.put("message", "Updated measures " + startMeasure + ".." + neededMeasures + " on track " + trackNumber + ".");
        resultData.put("tab_preview", tabPreview);
        return makeSuccess(toolName, resultData, tabPreview);
    }

    private void updateMeasureStarts(TGSong song) {
        long start = TGDuration.QUARTER_TIME;
        long preciseStart = TGDuration.getPreciseStartingPoint();
        for (int i = 0; i < song.countMeasureHeaders(); i++) {
            TGMeasureHeader h = song.getMeasureHeader(i);
            long oldPrecise = h.getPreciseStart();
            h.setNumber(i + 1);
            h.setStart(start);
            h.setPreciseStart(preciseStart);
            long deltaPrecise = preciseStart - oldPrecise;
            if (deltaPrecise != 0) {
                for (int t = 0; t < song.countTracks(); t++) {
                    TGTrack trk = song.getTrack(t);
                    if (i < trk.countMeasures()) {
                        TGMeasure m = trk.getMeasure(i);
                        for (TGBeat b : m.getBeats()) {
                            b.setPreciseStart(b.getPreciseStart() + deltaPrecise);
                        }
                    }
                }
            }
            start += h.getLength();
            preciseStart += h.getPreciseLength();
        }
    }

    private TGChord buildTGChord(TGFactory factory, String name, int firstFret, int[] strings) {
        int len = strings != null && strings.length > 0 ? strings.length : 6;
        TGChord chord = factory.newChord(len);
        chord.setName(name);
        chord.setFirstFret(firstFret);
        if (strings != null) {
            for (int i = 0; i < strings.length; i++) {
                chord.addFretValue(i, strings[i]);
            }
        }
        return chord;
    }

    private void applyNoteEffects(TGFactory factory, TGNote note, Map<String, Object> nRec, boolean forceDead) {
        Map<String, Object> nestedEff = SimpleJson.asMap(nRec.get("effect"));
        TGNoteEffect eff = note.getEffect();

        if (readBoolEffect(nRec, nestedEff, "vibrato")) {
            eff.setVibrato(true);
        }
        if (readBoolEffect(nRec, nestedEff, "hammer")) {
            eff.setHammer(true);
        }
        Object slideVal = readPropEffect(nRec, nestedEff, "slide");
        if (Boolean.TRUE.equals(slideVal) || (slideVal instanceof String && !((String) slideVal).isEmpty())) {
            eff.setSlide(true);
        }
        if (readBoolEffect(nRec, nestedEff, "palmMute")) {
            eff.setPalmMute(true);
        }
        if (readBoolEffect(nRec, nestedEff, "staccato")) {
            eff.setStaccato(true);
        }
        if (readBoolEffect(nRec, nestedEff, "letRing")) {
            eff.setLetRing(true);
        }
        if (readBoolEffect(nRec, nestedEff, "ghostNote")) {
            eff.setGhostNote(true);
        }
        if (readBoolEffect(nRec, nestedEff, "accentuated")) {
            eff.setAccentuatedNote(true);
        }
        if (readBoolEffect(nRec, nestedEff, "heavyAccentuated")) {
            eff.setHeavyAccentuatedNote(true);
        }
        if (readBoolEffect(nRec, nestedEff, "tapping")) {
            eff.setTapping(true);
        }
        if (readBoolEffect(nRec, nestedEff, "slapping")) {
            eff.setSlapping(true);
        }
        if (readBoolEffect(nRec, nestedEff, "popping")) {
            eff.setPopping(true);
        }
        if (readBoolEffect(nRec, nestedEff, "fadeIn")) {
            eff.setFadeIn(true);
        }

        Double bendSemitones = readDoubleEffect(nRec, nestedEff, "bend_semitones");
        if (bendSemitones != null && bendSemitones > 0) {
            TGEffectBend bend = factory.newEffectBend();
            int val = Math.max(1, (int) Math.round(bendSemitones * TGEffectBend.SEMITONE_LENGTH));
            bend.addPoint(0, 0);
            bend.addPoint(6, val);
            bend.addPoint(12, val);
            eff.setBend(bend);
        }

        Object harmonicVal = readPropEffect(nRec, nestedEff, "harmonic");
        if (Boolean.TRUE.equals(harmonicVal) || harmonicVal instanceof String) {
            int hType = TGEffectHarmonic.TYPE_NATURAL;
            if ("artificial".equals(harmonicVal)) {
                hType = TGEffectHarmonic.TYPE_ARTIFICIAL;
            } else if ("pinch".equals(harmonicVal)) {
                hType = TGEffectHarmonic.TYPE_PINCH;
            } else if ("tap".equals(harmonicVal) || "tapped".equals(harmonicVal)) {
                hType = TGEffectHarmonic.TYPE_TAPPED;
            } else if ("semi".equals(harmonicVal)) {
                hType = TGEffectHarmonic.TYPE_SEMI;
            }
            TGEffectHarmonic harmonic = factory.newEffectHarmonic();
            harmonic.setType(hType);
            harmonic.setData(0);
            eff.setHarmonic(harmonic);
        }

        if (forceDead || readBoolEffect(nRec, nestedEff, "deadNote")) {
            eff.setDeadNote(true);
        }
    }

    private boolean readBoolEffect(Map<String, Object> top, Map<String, Object> nested, String key) {
        Boolean b = SimpleJson.getOptionalBoolean(top, key);
        if (b != null) {
            return b;
        }
        return nested != null && SimpleJson.getBoolean(nested, key, false);
    }

    private Double readDoubleEffect(Map<String, Object> top, Map<String, Object> nested, String key) {
        Double d = SimpleJson.getOptionalDouble(top, key);
        if (d != null) {
            return d;
        }
        return nested != null ? SimpleJson.getOptionalDouble(nested, key) : null;
    }

    private Object readPropEffect(Map<String, Object> top, Map<String, Object> nested, String key) {
        Object val = top.get(key);
        if (val != null) {
            return val;
        }
        return nested != null ? nested.get(key) : null;
    }

    // ---- Serialization Helpers ----

    private Map<String, Object> buildScoreSummaryDict(TGSong song) {
        TGMeasureHeader firstHeader = song.countMeasureHeaders() > 0 ? song.getMeasureHeader(0) : null;
        int tempo = firstHeader != null ? firstHeader.getTempo().getQuarterValue() : 120;
        String ts = firstHeader != null
                ? firstHeader.getTimeSignature().getNumerator() + "/" + firstHeader.getTimeSignature().getDenominator().getValue()
                : "4/4";

        List<Map<String, Object>> tracksArr = new ArrayList<>();
        for (int i = 0; i < song.countTracks(); i++) {
            tracksArr.add(serializeTrackSummary(song, song.getTrack(i)));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        String name = song.getName();
        out.put("title", (name != null && !name.isEmpty()) ? name : "Untitled");
        out.put("artist", song.getArtist() != null ? song.getArtist() : "");
        out.put("album", song.getAlbum() != null ? song.getAlbum() : "");
        out.put("author", song.getAuthor() != null ? song.getAuthor() : "");
        out.put("tempo", tempo);
        out.put("time_signature", ts);
        out.put("total_measures", song.countMeasureHeaders());
        out.put("tracks", tracksArr);
        return out;
    }

    private Map<String, Object> serializeTrackSummary(TGSong song, TGTrack track) {
        List<Integer> tuningArr = new ArrayList<>();
        for (TGString s : track.getStrings()) {
            tuningArr.add(s.getValue());
        }
        int program = TGChannel.DEFAULT_PROGRAM;
        int bank = TGChannel.DEFAULT_BANK;
        if (song != null) {
            TGChannel ch = songManager.getChannel(song, track.getChannelId());
            if (ch != null) {
                program = ch.getProgram();
                bank = ch.getBank();
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("number", track.getNumber());
        out.put("name", track.getName());
        out.put("instrument", program);
        out.put("bank", bank);
        out.put("channel", track.getChannelId());
        out.put("strings_count", track.stringCount());
        out.put("tuning", tuningArr);
        out.put("fret_count", track.getMaxFret());
        out.put("capo", track.getOffset());
        out.put("is_percussion", track.isPercussion());
        out.put("is_mute", track.isMute());
        out.put("is_solo", track.isSolo());
        out.put("measure_count", track.countMeasures());
        return out;
    }

    private Map<String, Object> serializeMeasure(TGMeasure measure) {
        List<Map<String, Object>> beatsOut = new ArrayList<>();
        for (TGBeat beat : measure.getBeats()) {
            beatsOut.add(serializeBeat(beat));
        }
        TGMeasureHeader header = measure.getHeader();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("number", measure.getNumber());
        out.put("time_signature",
                header.getTimeSignature().getNumerator() + "/" + header.getTimeSignature().getDenominator().getValue());
        out.put("tempo", header.getTempo().getQuarterValue());
        out.put("beats", beatsOut);
        TGMarker marker = measure.getMarker();
        if (marker != null && marker.getTitle() != null && !marker.getTitle().isEmpty()) {
            out.put("marker", marker.getTitle());
        }
        return out;
    }

    private Map<String, Object> serializeBeat(TGBeat beat) {
        TGVoice voice0 = beat.getVoice(0);
        TGDuration dur = voice0 != null ? voice0.getDuration() : songManager.getFactory().newDuration();
        List<Map<String, Object>> notesOut = new ArrayList<>();
        for (int v = 0; v < beat.countVoices(); v++) {
            TGVoice vc = beat.getVoice(v);
            if (vc != null && !vc.isEmpty()) {
                for (TGNote n : vc.getNotes()) {
                    notesOut.add(serializeNote(n));
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("duration", durationValueToName(dur.getValue()));
        out.put("dotted", dur.isDotted());
        out.put("notes", notesOut);
        if (dur.getDivision().getEnters() != 1 || dur.getDivision().getTimes() != 1) {
            out.put("tuplet", dur.getDivision().getEnters() + ":" + dur.getDivision().getTimes());
        }
        if (beat.getChord() != null) {
            TGChord ch = beat.getChord();
            List<Integer> chStrings = new ArrayList<>(ch.countStrings());
            for (int v : ch.getStrings()) {
                chStrings.add(v);
            }
            Map<String, Object> chordRec = new LinkedHashMap<>();
            chordRec.put("name", ch.getName());
            chordRec.put("first_fret", ch.getFirstFret());
            chordRec.put("strings", chStrings);
            out.put("chord", chordRec);
        }
        if (beat.getText() != null && beat.getText().getValue() != null && !beat.getText().getValue().isEmpty()) {
            out.put("text", beat.getText().getValue());
        }
        if (beat.getStroke().getDirection() == TGStroke.STROKE_DOWN) {
            out.put("stroke", "down");
        } else if (beat.getStroke().getDirection() == TGStroke.STROKE_UP) {
            out.put("stroke", "up");
        }
        return out;
    }

    private Map<String, Object> serializeNote(TGNote note) {
        TGNoteEffect eff = note.getEffect();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("string", note.getString());
        out.put("fret", eff.isDeadNote() ? -1 : note.getValue());
        out.put("velocity", note.getVelocity());

        if (eff.hasAnyEffect()) {
            Map<String, Object> effObj = new LinkedHashMap<>();
            if (eff.isHammer()) {
                effObj.put("hammer", true);
            }
            if (eff.isSlide()) {
                effObj.put("slide", "shift");
            }
            if (eff.isBend() && eff.getBend() != null) {
                int maxVal = 0;
                for (TGEffectBend.BendPoint pt : eff.getBend().getPoints()) {
                    if (pt.getValue() > maxVal) {
                        maxVal = pt.getValue();
                    }
                }
                effObj.put("bend_semitones", (double) maxVal / TGEffectBend.SEMITONE_LENGTH);
            }
            if (eff.isVibrato()) {
                effObj.put("vibrato", true);
            }
            if (eff.isPalmMute()) {
                effObj.put("palmMute", true);
            }
            if (eff.isGhostNote()) {
                effObj.put("ghostNote", true);
            }
            if (eff.isDeadNote()) {
                effObj.put("deadNote", true);
            }
            if (eff.isAccentuatedNote()) {
                effObj.put("accentuated", true);
            }
            if (eff.isHeavyAccentuatedNote()) {
                effObj.put("heavyAccentuated", true);
            }
            if (eff.isLetRing()) {
                effObj.put("letRing", true);
            }
            if (eff.isStaccato()) {
                effObj.put("staccato", true);
            }
            if (eff.isHarmonic() && eff.getHarmonic() != null) {
                effObj.put("harmonic",
                        eff.getHarmonic().getType() == TGEffectHarmonic.TYPE_NATURAL ? "natural" : "artificial");
            }
            out.put("effect", effObj);
        }
        return out;
    }

    private ToolExecutionResult makeSuccess(String toolName, Map<String, Object> data, String tabPreview) {
        String jsonText = SimpleJson.stringifyPretty(data);
        return new ToolExecutionResult(true, toolName, jsonText, data, tabPreview);
    }

    private ToolExecutionResult makeError(String toolName, String message) {
        Map<String, Object> errData = new LinkedHashMap<>();
        errData.put("error", message);
        return new ToolExecutionResult(false, toolName, SimpleJson.stringify(errData), errData, null);
    }

    // ---- Utility Converters ----

    private static int[] resolveTuningValues(Object tuningInput) {
        if (tuningInput instanceof String) {
            int[] preset = TUNING_PRESETS.get(((String) tuningInput).trim());
            if (preset != null) {
                return Arrays.copyOf(preset, preset.length);
            }
        } else if (tuningInput instanceof List<?>) {
            List<?> arr = (List<?>) tuningInput;
            List<Integer> vals = new ArrayList<>();
            for (Object item : arr) {
                if (item instanceof Number) {
                    vals.add(((Number) item).intValue());
                }
            }
            if (!vals.isEmpty()) {
                int[] out = new int[vals.size()];
                for (int i = 0; i < vals.size(); i++) {
                    out[i] = vals.get(i);
                }
                return out;
            }
        }
        int[] def = TUNING_PRESETS.get("standard_6");
        return Arrays.copyOf(def, def.length);
    }

    private static int[] resolveInstrument(Object instInput) {
        if (instInput instanceof Number) {
            return new int[]{clamp(((Number) instInput).intValue(), 0, 127), TGChannel.DEFAULT_BANK};
        }
        if (instInput instanceof String) {
            String id = ((String) instInput).trim().toLowerCase(Locale.ROOT);
            switch (id) {
                case "acoustic_nylon":
                    return new int[]{24, TGChannel.DEFAULT_BANK};
                case "acoustic_steel":
                    return new int[]{25, TGChannel.DEFAULT_BANK};
                case "electric_jazz":
                    return new int[]{26, TGChannel.DEFAULT_BANK};
                case "electric_clean":
                case "electric_guitar":
                case "clean_guitar":
                    return new int[]{27, TGChannel.DEFAULT_BANK};
                case "electric_muted":
                    return new int[]{28, TGChannel.DEFAULT_BANK};
                case "overdriven_guitar":
                    return new int[]{29, TGChannel.DEFAULT_BANK};
                case "distortion_guitar":
                    return new int[]{30, TGChannel.DEFAULT_BANK};
                case "electric_bass_finger":
                case "bass":
                case "electric_bass":
                    return new int[]{33, TGChannel.DEFAULT_BANK};
                case "electric_bass_pick":
                    return new int[]{34, TGChannel.DEFAULT_BANK};
                case "drums":
                case "percussion":
                case "standard_drums":
                    return new int[]{0, TGChannel.DEFAULT_PERCUSSION_BANK};
                default:
                    int parsed = parseIntOrDefault(id, -1);
                    if (parsed >= 0) {
                        return new int[]{clamp(parsed, 0, 127), TGChannel.DEFAULT_BANK};
                    }
                    break;
            }
        }
        return new int[]{27, TGChannel.DEFAULT_BANK};
    }

    private static String durationValueToName(int value) {
        switch (value) {
            case TGDuration.WHOLE:
                return "whole";
            case TGDuration.HALF:
                return "half";
            case TGDuration.QUARTER:
                return "quarter";
            case TGDuration.EIGHTH:
                return "eighth";
            case TGDuration.SIXTEENTH:
                return "16th";
            case TGDuration.THIRTY_SECOND:
                return "32nd";
            case TGDuration.SIXTY_FOURTH:
                return "64th";
            default:
                return "quarter";
        }
    }

    private static int durationNameToValue(String name) {
        if (name == null) {
            return TGDuration.QUARTER;
        }
        Integer v = DURATION_VALUES.get(name.trim());
        return v != null ? v : TGDuration.QUARTER;
    }

    private static int durationNameToTicks(String name, boolean dotted) {
        Integer base = name != null ? DURATION_TICKS.get(name.trim()) : null;
        int ticks = base != null ? base : 480;
        return dotted ? (ticks * 3) / 2 : ticks;
    }

    private static TGColor newColor(TGFactory factory, int r, int g, int b) {
        TGColor c = factory.newColor();
        c.setR(r);
        c.setG(g);
        c.setB(b);
        return c;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static int parseIntOrDefault(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    // ---- OpenAI Function Calling & MCP Tool Schemas ----

    public List<Map<String, Object>> getOpenAiToolDefinitions() {
        if (openAiToolsCache != null) {
            return openAiToolsCache;
        }

        Map<String, Object> noteProps = new LinkedHashMap<>();
        noteProps.put("string", schemaProp("integer", "1-based string number (1 = high E, 6 = low E)"));
        noteProps.put("fret", schemaProp("integer", "Fret number (0 = open, 1..24 = fretted, -1 = dead note)"));
        noteProps.put("velocity", schemaProp("integer", "MIDI velocity 15..127 (default 95)"));
        noteProps.put("duration", schemaProp("string", "Optional note duration for add_riff (whole, half, quarter, eighth, 16th, 32nd)"));
        noteProps.put("dotted", schemaProp("boolean", "Dotted duration"));
        noteProps.put("hammer", schemaProp("boolean", "Hammer-on / pull-off"));
        noteProps.put("slide", schemaProp("boolean", "Slide to next note"));
        noteProps.put("bend_semitones", schemaProp("number", "Bend pitch in semitones (e.g. 1.0 half-step, 2.0 full-step)"));
        noteProps.put("vibrato", schemaProp("boolean", "Vibrato"));
        noteProps.put("palmMute", schemaProp("boolean", "Palm mute"));
        noteProps.put("ghostNote", schemaProp("boolean", "Ghost note"));
        noteProps.put("deadNote", schemaProp("boolean", "Dead / muted note"));
        noteProps.put("accentuated", schemaProp("boolean", "Accentuated note"));
        noteProps.put("heavyAccentuated", schemaProp("boolean", "Heavy accentuated note"));
        noteProps.put("letRing", schemaProp("boolean", "Let ring"));
        noteProps.put("staccato", schemaProp("boolean", "Staccato"));
        noteProps.put("harmonic", enumProp("Harmonic type", Arrays.asList("natural", "artificial", "pinch", "tap", "semi")));

        Map<String, Object> noteSchema = objectSchema("Note specification", noteProps, Arrays.asList("string", "fret"));
        Map<String, Object> notesArrProp = arraySchema("Array of notes in this beat", noteSchema);

        Map<String, Object> beatProps = new LinkedHashMap<>();
        beatProps.put("duration", enumProp("Beat duration",
                Arrays.asList("whole", "half", "quarter", "eighth", "16th", "32nd", "64th")));
        beatProps.put("dotted", schemaProp("boolean", "Whether beat is dotted"));
        beatProps.put("tuplet", schemaProp("string", "Optional tuplet ratio such as \"3:2\""));
        beatProps.put("chord", schemaProp("string", "Optional chord name (e.g. \"Am\", \"G\", \"Cmaj7\")"));
        beatProps.put("text", schemaProp("string", "Optional beat annotation text"));
        beatProps.put("stroke", enumProp("Strum stroke direction", Arrays.asList("down", "up")));
        beatProps.put("notes", notesArrProp);

        Map<String, Object> beatSchema = objectSchema("Beat definition", beatProps, Arrays.asList("duration", "notes"));
        Map<String, Object> beatsArrProp = arraySchema("Ordered beats inside the measure", beatSchema);

        Map<String, Object> measureProps = new LinkedHashMap<>();
        measureProps.put("marker", schemaProp("string", "Optional section marker (e.g. \"Intro\", \"Verse 1\", \"Chorus\")"));
        measureProps.put("tempo", schemaProp("integer", "Optional measure tempo BPM"));
        measureProps.put("time_signature", schemaProp("string", "Optional measure time signature (e.g. \"4/4\", \"3/4\", \"6/8\")"));
        measureProps.put("beats", beatsArrProp);

        Map<String, Object> measureSchema = objectSchema("Measure data", measureProps, Collections.singletonList("beats"));
        Map<String, Object> measuresArrProp = arraySchema("List of measure definitions", measureSchema);

        Map<String, Object> trackPresetProps = new LinkedHashMap<>();
        trackPresetProps.put("name", schemaProp("string", "Track display name"));
        trackPresetProps.put("tuning", schemaProp("string", "Tuning preset (standard_6, drop_d, dadgad, open_d, open_g, half_step_down, bass_4_standard, 7_string_standard)"));
        trackPresetProps.put("instrument", schemaProp("string", "Instrument preset (electric_clean, distortion_guitar, overdriven_guitar, acoustic_steel, acoustic_nylon, electric_bass_finger, standard_drums)"));
        Map<String, Object> trackPresetsArr = arraySchema("Initial tracks list",
                objectSchema("Track preset", trackPresetProps, Collections.emptyList()));

        Map<String, Object> riffNotesArr = arraySchema("Sequential list of notes for the riff/melody", noteSchema);

        List<Map<String, Object>> defs = new ArrayList<>();
        defs.add(openAiTool(
                "tuxguitar_get_score_summary",
                "Get a summary of the current guitar score: title, artist, tempo, time signature, total measures, and all tracks.",
                paramsSchema(Collections.emptyMap(), Collections.emptyList())
        ));
        defs.add(openAiTool(
                "tuxguitar_read_measures",
                "Read detailed measure, beat, note (string, fret, velocity, effects), and chord data from a track.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track index (default 1)"),
                        "start_measure", schemaProp("integer", "1-based start measure number (default 1)"),
                        "end_measure", schemaProp("integer", "1-based end measure number (default 4)")
                ), Collections.emptyList())
        ));
        defs.add(openAiTool(
                "tuxguitar_get_ascii_tab",
                "Render a track section as visual ASCII guitar tablature with chord headers, string names, and techniques.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track index (default 1)"),
                        "start_measure", schemaProp("integer", "1-based start measure number (default 1)"),
                        "end_measure", schemaProp("integer", "1-based end measure number (default 4)")
                ), Collections.emptyList())
        ));
        defs.add(openAiTool(
                "tuxguitar_get_chord_info",
                "Look up guitar fingering, string frets, first fret, and notes for a chord name.",
                paramsSchema(mapOf(
                        "chord_name", schemaProp("string", "Chord symbol (e.g. \"Am\", \"Cmaj7\", \"F#m\", \"D5\", \"Gadd9\")")
                ), Collections.singletonList("chord_name"))
        ));
        defs.add(openAiTool(
                "tuxguitar_list_chords",
                "List all available chord voicings and strumming/arpeggio patterns in the built-in library.",
                paramsSchema(Collections.emptyMap(), Collections.emptyList())
        ));
        defs.add(openAiTool(
                "tuxguitar_create_score",
                "Create a new guitar tablature score in the live editor (undoable).",
                paramsSchema(mapOf(
                        "title", schemaProp("string", "Song title"),
                        "artist", schemaProp("string", "Artist / composer name"),
                        "tempo", schemaProp("integer", "Tempo in BPM (20..320, default 120)"),
                        "time_signature", schemaProp("string", "Time signature (e.g. \"4/4\", \"3/4\", \"6/8\")"),
                        "tracks", trackPresetsArr
                ), Collections.emptyList())
        ));
        defs.add(openAiTool(
                "tuxguitar_add_track",
                "Add a new instrument track to the current score.",
                paramsSchema(mapOf(
                        "name", schemaProp("string", "Track name (e.g. \"Lead Guitar\", \"Bass\")"),
                        "tuning", schemaProp("string", "Tuning preset (standard_6, drop_d, dadgad, open_d, open_g, half_step_down, bass_4_standard, 7_string_standard)"),
                        "instrument", schemaProp("string", "GM instrument preset (electric_clean, distortion_guitar, overdriven_guitar, acoustic_steel, acoustic_nylon, electric_bass_finger, standard_drums)")
                ), Collections.singletonList("name"))
        ));
        defs.add(openAiTool(
                "tuxguitar_remove_track",
                "Remove a track from the current score by 1-based track number.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number to remove")
                ), Collections.singletonList("track_number"))
        ));
        defs.add(openAiTool(
                "tuxguitar_write_measures",
                "Write or overwrite measures, beats, notes, chords, and playing effects on a track. Automatically returns an ASCII tab preview.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number"),
                        "start_measure", schemaProp("integer", "1-based start measure number"),
                        "measures_data", measuresArrProp
                ), Arrays.asList("track_number", "start_measure", "measures_data"))
        ));
        defs.add(openAiTool(
                "tuxguitar_add_riff",
                "Write a lead melody, solo, or riff note-by-note; automatically packs notes across measures.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number"),
                        "start_measure", schemaProp("integer", "1-based starting measure"),
                        "notes_list", riffNotesArr,
                        "default_duration", enumProp("Default note duration if omitted",
                                Arrays.asList("whole", "half", "quarter", "eighth", "16th", "32nd"))
                ), Arrays.asList("track_number", "start_measure", "notes_list"))
        ));
        defs.add(openAiTool(
                "tuxguitar_add_chord_progression",
                "Fill consecutive measures with a chord progression using a built-in strumming or fingerpicking pattern.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number"),
                        "start_measure", schemaProp("integer", "1-based starting measure"),
                        "progression", arraySchema("Ordered list of chord names, one per measure (e.g. [\"Am\", \"F\", \"C\", \"G\"])",
                                schemaProp("string", "Chord name")),
                        "strum_pattern", enumProp("Rhythm pattern", Arrays.asList(
                                "down_down_up_down_up",
                                "quarter_4",
                                "half_half",
                                "whole",
                                "eighth_8",
                                "folk_arpeggio",
                                "metal_chug"
                        ))
                ), Arrays.asList("track_number", "start_measure", "progression"))
        ));
        defs.add(openAiTool(
                "tuxguitar_transpose",
                "Transpose notes (and optionally chords) by semitones on one track or all tracks.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track index, or 0 for all tracks"),
                        "semitones", schemaProp("integer", "Semitone offset (e.g. +2 or -1)"),
                        "try_keep_string", schemaProp("boolean", "Try keeping notes on the same string"),
                        "apply_to_chords", schemaProp("boolean", "Also transpose chord diagrams")
                ), Collections.singletonList("semitones"))
        ));
        defs.add(openAiTool(
                "tuxguitar_add_marker",
                "Add a section marker (e.g. \"Intro\", \"Verse 1\", \"Chorus\", \"Solo\") at a measure.",
                paramsSchema(mapOf(
                        "measure_number", schemaProp("integer", "1-based measure number"),
                        "title", schemaProp("string", "Marker title")
                ), Arrays.asList("measure_number", "title"))
        ));
        defs.add(openAiTool(
                "tuxguitar_set_tempo",
                "Set the tempo (BPM) starting at a specific measure.",
                paramsSchema(mapOf(
                        "measure_number", schemaProp("integer", "1-based measure number"),
                        "tempo", schemaProp("integer", "Tempo in BPM (20..320)"),
                        "apply_to_end", schemaProp("boolean", "Apply through end of score (default true)")
                ), Arrays.asList("measure_number", "tempo"))
        ));
        defs.add(openAiTool(
                "tuxguitar_set_time_signature",
                "Change the time signature (e.g. 4/4, 3/4, 6/8) at a specific measure.",
                paramsSchema(mapOf(
                        "measure_number", schemaProp("integer", "1-based measure number"),
                        "numerator", schemaProp("integer", "Time signature numerator (e.g. 4, 3, 6)"),
                        "denominator", schemaProp("integer", "Time signature denominator (e.g. 4, 8)"),
                        "apply_to_end", schemaProp("boolean", "Apply through end of score (default true)")
                ), Arrays.asList("measure_number", "numerator", "denominator"))
        ));
        defs.add(openAiTool(
                "tuxguitar_set_track_mix",
                "Update track mute, solo, volume, pan/balance, reverb, chorus, capo, name, or instrument.",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number"),
                        "name", schemaProp("string", "Optional new track name"),
                        "mute", schemaProp("boolean", "Mute track"),
                        "solo", schemaProp("boolean", "Solo track"),
                        "volume", schemaProp("integer", "Channel volume 0..127"),
                        "balance", schemaProp("integer", "Stereo pan/balance 0..127 (64=center)"),
                        "reverb", schemaProp("integer", "Reverb send 0..127"),
                        "chorus", schemaProp("integer", "Chorus send 0..127"),
                        "capo", schemaProp("integer", "Capo fret offset 0..24"),
                        "instrument", schemaProp("string", "GM instrument preset name or program number"),
                        "program", schemaProp("integer", "MIDI program 0..127"),
                        "bank", schemaProp("integer", "MIDI bank (0=melodic, 128=percussion)")
                ), Collections.singletonList("track_number"))
        ));
        defs.add(openAiTool(
                "tuxguitar_playback_control",
                "Control score playback (play, pause, stop, seek, status, speed, metronome, loop).",
                paramsSchema(mapOf(
                        "action", enumProp("Playback command", Arrays.asList(
                                "play", "pause", "stop", "seek", "status",
                                "set_speed", "set_metronome", "set_loop", "clear_loop"
                        )),
                        "measure_number", schemaProp("integer", "Measure number for seek or set_loop start"),
                        "end_measure", schemaProp("integer", "End measure for set_loop"),
                        "speed", schemaProp("number", "Playback speed multiplier 0.25..2.0 for set_speed"),
                        "metronome", schemaProp("boolean", "Enable or disable metronome for set_metronome")
                ), Collections.singletonList("action"))
        ));
        defs.add(openAiTool(
                "tuxguitar_export_ascii",
                "Export ASCII tablature text for a specific track or all tracks (track_number=0).",
                paramsSchema(mapOf(
                        "track_number", schemaProp("integer", "1-based track number, or 0 for all tracks"),
                        "start_measure", schemaProp("integer", "Start measure number (default 1)"),
                        "end_measure", schemaProp("integer", "Optional end measure number")
                ), Collections.emptyList())
        ));

        openAiToolsCache = Collections.unmodifiableList(defs);
        return openAiToolsCache;
    }

    public List<Map<String, Object>> getMcpToolDefinitions() {
        List<Map<String, Object>> openAiDefs = getOpenAiToolDefinitions();
        List<Map<String, Object>> out = new ArrayList<>(openAiDefs.size());
        for (Map<String, Object> def : openAiDefs) {
            Map<String, Object> fn = SimpleJson.asMap(def.get("function"));
            if (fn == null) {
                continue;
            }
            Map<String, Object> mcp = new LinkedHashMap<>();
            mcp.put("name", fn.get("name"));
            mcp.put("description", fn.get("description"));
            mcp.put("inputSchema", fn.get("parameters"));
            out.add(mcp);
        }
        return out;
    }

    // ---- Schema Builder Helpers ----

    private static Map<String, Object> openAiTool(String name, String description, Map<String, Object> parameters) {
        Map<String, Object> fn = new LinkedHashMap<>();
        fn.put("name", name);
        fn.put("description", description);
        fn.put("parameters", parameters);
        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("function", fn);
        return tool;
    }

    private static Map<String, Object> paramsSchema(Map<String, Object> properties, List<String> required) {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("type", "object");
        obj.put("properties", properties);
        obj.put("required", required);
        return obj;
    }

    private static Map<String, Object> objectSchema(
            String description,
            Map<String, Object> properties,
            List<String> required
    ) {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("type", "object");
        obj.put("description", description);
        obj.put("properties", properties);
        obj.put("required", required);
        return obj;
    }

    private static Map<String, Object> arraySchema(String description, Map<String, Object> items) {
        Map<String, Object> arr = new LinkedHashMap<>();
        arr.put("type", "array");
        arr.put("description", description);
        arr.put("items", items);
        return arr;
    }

    private static Map<String, Object> schemaProp(String type, String description) {
        Map<String, Object> prop = new LinkedHashMap<>();
        prop.put("type", type);
        prop.put("description", description);
        return prop;
    }

    private static Map<String, Object> enumProp(String description, List<String> values) {
        Map<String, Object> prop = schemaProp("string", description);
        prop.put("enum", values);
        return prop;
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }
}
