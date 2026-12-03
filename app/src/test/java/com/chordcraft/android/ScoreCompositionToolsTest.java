package com.chordcraft.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.chordcraft.android.api.ScoreCompositionTools;
import com.chordcraft.android.core.ChordCraftDemoSong;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.tuxguitar.graphics.control.TGFactoryImpl;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/** End-to-end tests of the tool router used by the AI composer and the local MCP server. */
public class ScoreCompositionToolsTest {

    private TGSong song;
    private TGSongManager songManager;
    private ScoreCompositionTools tools;

    private static Map<String, Object> args(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    private static int countNotes(TGTrack track) {
        int total = 0;
        for (int i = 0; i < track.countMeasures(); i++) {
            TGMeasure m = track.getMeasure(i);
            for (TGBeat b : m.getBeats()) {
                if (b.getVoice(0) != null) {
                    total += b.getVoice(0).countNotes();
                }
            }
        }
        return total;
    }

    private static long totalDuration(TGMeasure measure) {
        long total = 0;
        for (TGBeat b : measure.getBeats()) {
            if (b.getVoice(0) != null) {
                total += b.getVoice(0).getDuration().getTime();
            }
        }
        return total;
    }

    @Before
    public void setUp() {
        songManager = new TGSongManager(new TGFactoryImpl());
        song = ChordCraftDemoSong.createDemoSong(songManager);
        tools = new ScoreCompositionTools(new ScoreCompositionTools.SongStateAdapter() {
            @Override public TGSong getSong() { return song; }
            @Override public void setSong(TGSong next) { song = next; }
            @Override public void beginBatch(String label) { }
            @Override public void endBatch() { }
            @Override public void notifySongChanged() { }
            @Override public ScoreCompositionTools.PlaybackController getPlaybackController() { return null; }
        }, songManager);
    }

    @Test
    public void demoSongIsPlayable() {
        assertNotNull(song);
        assertTrue(song.countTracks() >= 1);
        assertTrue(song.countMeasureHeaders() >= 4);
        assertTrue(countNotes(song.getTrack(0)) > 0);
    }

    @Test
    public void exposesEighteenToolsWithMatchingSchema() {
        List<Map<String, Object>> defs = tools.getOpenAiToolDefinitions();
        assertEquals(18, defs.size());
        List<String> names = tools.getToolNames();
        assertEquals(18, names.size());
        assertTrue(names.contains("tuxguitar_write_measures"));
        assertTrue(names.contains("tuxguitar_add_chord_progression"));
    }

    @Test
    public void createScoreProducesSingleTrackAndMeasure() {
        ScoreCompositionTools.ToolExecutionResult result = tools.executeTool("tuxguitar_create_score",
                args("title", "Unit", "tempo", 100, "time_signature", "4/4",
                        "tracks", Arrays.asList(args("name", "Lead", "tuning", "standard_6"))));
        assertTrue(result.content, result.ok);
        assertNotNull(song);
        assertEquals(1, song.countTracks());
        assertEquals(1, song.countMeasureHeaders());
        assertEquals(6, song.getTrack(0).stringCount());
        assertEquals(100, song.getMeasureHeader(0).getTempo().getQuarterValue());
    }

    @Test
    public void writeMeasuresKeepsMeasureLengthConsistent() {
        tools.executeTool("tuxguitar_create_score", args("title", "Unit", "time_signature", "4/4"));

        List<Object> beats = Arrays.asList(
                args("duration", "eighth", "notes", Arrays.asList(args("string", 1, "fret", 5))),
                args("duration", "eighth", "notes", Arrays.asList(args("string", 2, "fret", 5))),
                args("duration", "quarter", "notes", Arrays.asList(args("string", 3, "fret", 5))),
                args("duration", "half", "notes", Arrays.asList(args("string", 4, "fret", 5))));
        List<Object> measures = new ArrayList<>();
        measures.add(args("beats", beats));

        ScoreCompositionTools.ToolExecutionResult result = tools.executeTool("tuxguitar_write_measures",
                args("track_number", 1, "start_measure", 1, "measures_data", measures));
        assertTrue(result.content, result.ok);

        TGMeasure measure = song.getTrack(0).getMeasure(0);
        assertEquals(4, measure.countBeats());
        // 4/4 at 960 ticks per quarter
        assertEquals(3840L, totalDuration(measure));
    }

    @Test
    public void chordProgressionCreatesOneMeasurePerChord() {
        tools.executeTool("tuxguitar_create_score", args("title", "Unit", "time_signature", "4/4"));
        ScoreCompositionTools.ToolExecutionResult result = tools.executeTool(
                "tuxguitar_add_chord_progression",
                args("track_number", 1, "start_measure", 1,
                        "progression", Arrays.asList("Am", "F", "C", "G"),
                        "strum_pattern", "arpeggio"));
        assertTrue(result.content, result.ok);

        TGTrack track = song.getTrack(0);
        assertTrue("progression should extend the song", track.countMeasures() >= 4);
        assertEquals(3840L, totalDuration(track.getMeasure(0)));
        assertTrue(countNotes(track) > 0);
    }

    @Test
    public void invalidArgumentsReturnErrorsInsteadOfThrowing() {
        ScoreCompositionTools.ToolExecutionResult unknown = tools.executeTool("no_such_tool", args());
        assertFalse(unknown.ok);

        ScoreCompositionTools.ToolExecutionResult emptyPayload = tools.executeTool(
                "tuxguitar_write_measures",
                args("track_number", 1, "start_measure", 1, "measures_data", new ArrayList<>()));
        assertFalse(emptyPayload.ok);

        ScoreCompositionTools.ToolExecutionResult badProgression = tools.executeTool(
                "tuxguitar_add_chord_progression",
                args("track_number", 1, "start_measure", 1, "progression", new ArrayList<>()));
        assertFalse(badProgression.ok);
    }

    @Test
    public void asciiExportContainsTablature() {
        ScoreCompositionTools.ToolExecutionResult result = tools.executeTool(
                "tuxguitar_get_ascii_tab", args("track_number", 1, "start_measure", 1, "end_measure", 2));
        assertTrue(result.content, result.ok);
        assertNotNull(result.tabPreview);
        assertTrue(result.tabPreview.contains("e|"));
        assertTrue(result.tabPreview.contains("Track: 1"));
    }

    @Test
    public void removeTrackKeepsAtLeastOneTrack() {
        ScoreCompositionTools.ToolExecutionResult only = tools.executeTool(
                "tuxguitar_remove_track", args("track_number", 1));
        assertFalse("must never delete the last track", only.ok);
    }
}
