package com.chordcraft.android.core;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGMeasureManager;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGChord;
import app.tuxguitar.song.models.TGColor;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMarker;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTempo;
import app.tuxguitar.song.models.TGTimeSignature;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVelocities;
import app.tuxguitar.song.models.TGVoice;

import java.util.List;

/**
 * Builds the default startup demo piece: "Midnight Fingerstyle" (8 measures, 4/4, 92 BPM, E minor).
 */
public final class ChordCraftDemoSong {

    private ChordCraftDemoSong() {
    }

    public static TGSong createDemoSong(TGSongManager songManager) {
        TGFactory factory = songManager.getFactory();
        TGSong song = factory.newSong();
        song.setName("Midnight Fingerstyle");
        song.setArtist("ChordCraft Studio");
        song.setAlbum("Acoustic Sessions");
        song.setAuthor("ChordCraft");

        // Channel: Acoustic Guitar (Nylon) = GM program 24
        TGChannel channel = factory.newChannel();
        channel.setChannelId(1);
        channel.setProgram((short) 24);
        channel.setVolume((short) 115);
        channel.setBalance((short) 64);
        channel.setName("Nylon Guitar");
        song.addChannel(channel);

        // Track 1: 6-string standard tuning (E4 B3 G3 D3 A2 E2)
        TGTrack track = factory.newTrack();
        track.setNumber(1);
        track.setName("Fingerstyle Guitar");
        track.setChannelId(channel.getChannelId());
        track.getColor().setR(10);
        track.getColor().setG(132);
        track.getColor().setB(255);
        List<TGString> strings = songManager.createDefaultInstrumentStrings();
        track.setStrings(strings);
        song.addTrack(track);

        // 8 measures, 4/4 time, 92 BPM
        int totalMeasures = 8;
        for (int i = 1; i <= totalMeasures; i++) {
            TGMeasureHeader header = factory.newHeader();
            header.setNumber(i);
            header.setStart(TGDuration.QUARTER_TIME + (long) (i - 1) * TGDuration.QUARTER_TIME * 4);
            TGTempo tempo = factory.newTempo();
            tempo.setQuarterValue(92);
            header.setTempo(tempo);

            TGTimeSignature ts = factory.newTimeSignature();
            ts.setNumerator(4);
            TGDuration denom = factory.newDuration();
            denom.setValue(TGDuration.QUARTER);
            ts.setDenominator(denom);
            header.setTimeSignature(ts);

            if (i == 1) {
                header.setMarker(createMarker(factory, i, "Intro", 10, 132, 255));
            } else if (i == 5) {
                header.setMarker(createMarker(factory, i, "Verse A", 48, 209, 88));
            }

            song.addMeasureHeader(header);

            TGMeasure measure = factory.newMeasure(header);
            measure.setClef(TGMeasure.CLEF_TREBLE);
            measure.setKeySignature(1); // G major / E minor (1 sharp)
            track.addMeasure(measure);
        }

        TGMeasureManager mm = songManager.getMeasureManager();

        // Measure 1: Em arpeggio (0, 2, 2, 0, 0, 0)
        populateArpeggioMeasure(factory, mm, track.getMeasure(0), "Em",
                new int[]{0, 2, 2, 0, 0, 0},
                new int[][]{
                        {6, 0}, {4, 2}, {3, 0}, {2, 0},
                        {1, 0}, {2, 0}, {3, 0}, {4, 2}
                });

        // Measure 2: Cmaj7 arpeggio (x, 3, 2, 0, 0, 0)
        populateArpeggioMeasure(factory, mm, track.getMeasure(1), "Cmaj7",
                new int[]{-1, 3, 2, 0, 0, 0},
                new int[][]{
                        {5, 3}, {4, 2}, {3, 0}, {2, 0},
                        {1, 0}, {2, 0}, {3, 0}, {4, 2}
                });

        // Measure 3: G arpeggio (3, 2, 0, 0, 3, 3)
        populateArpeggioMeasure(factory, mm, track.getMeasure(2), "G",
                new int[]{3, 2, 0, 0, 3, 3},
                new int[][]{
                        {6, 3}, {4, 0}, {3, 0}, {2, 3},
                        {1, 3}, {2, 3}, {3, 0}, {4, 0}
                });

        // Measure 4: D/F# arpeggio (2, x, 0, 2, 3, 2)
        populateArpeggioMeasure(factory, mm, track.getMeasure(3), "D/F#",
                new int[]{2, -1, 0, 2, 3, 2},
                new int[][]{
                        {6, 2}, {4, 0}, {3, 2}, {2, 3},
                        {1, 2}, {2, 3}, {3, 2}, {4, 0}
                });

        // Measure 5: Em melody + bass
        populateArpeggioMeasure(factory, mm, track.getMeasure(4), "Em",
                new int[]{0, 2, 2, 0, 0, 0},
                new int[][]{
                        {6, 0}, {3, 0}, {2, 0}, {1, 3},
                        {1, 2}, {2, 0}, {3, 0}, {1, 0}
                });

        // Measure 6: Am7 melody + bass
        populateArpeggioMeasure(factory, mm, track.getMeasure(5), "Am7",
                new int[]{-1, 0, 2, 0, 1, 0},
                new int[][]{
                        {5, 0}, {4, 2}, {3, 0}, {2, 1},
                        {1, 0}, {2, 1}, {3, 0}, {2, 0}
                });

        // Measure 7: B7 tension
        populateArpeggioMeasure(factory, mm, track.getMeasure(6), "B7",
                new int[]{-1, 2, 1, 2, 0, 2},
                new int[][]{
                        {5, 2}, {4, 1}, {3, 2}, {2, 0},
                        {1, 2}, {2, 0}, {3, 2}, {4, 1}
                });

        // Measure 8: Em resolution (final half-note chord)
        TGMeasure m8 = track.getMeasure(7);
        TGChord emFinal = createChord(factory, "Em", new int[]{0, 2, 2, 0, 0, 0});
        long m8Start = m8.getStart();
        addSingleBeatNotes(factory, mm, m8, m8Start, TGDuration.QUARTER, new int[][]{{6, 0}, {3, 0}});
        addSingleBeatNotes(factory, mm, m8, m8Start + TGDuration.QUARTER_TIME, TGDuration.QUARTER, new int[][]{{2, 0}, {1, 0}});
        TGBeat finalBeat = addSingleBeatNotes(factory, mm, m8, m8Start + TGDuration.QUARTER_TIME * 2L, TGDuration.HALF,
                new int[][]{{6, 0}, {4, 2}, {3, 0}, {2, 0}, {1, 0}});
        finalBeat.setChord(emFinal);

        // Attach chord diagrams to beats 0 of measures 1..7
        String[] chordNames = {"Em", "Cmaj7", "G", "D/F#", "Em", "Am7", "B7"};
        int[][] chordFrets = {
                {0, 2, 2, 0, 0, 0},
                {-1, 3, 2, 0, 0, 0},
                {3, 2, 0, 0, 3, 3},
                {2, -1, 0, 2, 3, 2},
                {0, 2, 2, 0, 0, 0},
                {-1, 0, 2, 0, 1, 0},
                {-1, 2, 1, 2, 0, 2}
        };
        for (int mIdx = 0; mIdx < 7; mIdx++) {
            TGMeasure m = track.getMeasure(mIdx);
            if (m.countBeats() > 0) {
                m.getBeat(0).setChord(createChord(factory, chordNames[mIdx], chordFrets[mIdx]));
            }
        }

        songManager.updatePreciseStart(song);
        songManager.autoCompleteSilences(song);
        songManager.updatePreciseStart(song);
        return song;
    }

    private static void populateArpeggioMeasure(
            TGFactory factory,
            TGMeasureManager mm,
            TGMeasure measure,
            String chordName,
            int[] chordFrets,
            int[][] eighthPattern
    ) {
        long start = measure.getStart();
        long eighthTime = TGDuration.QUARTER_TIME / 2L;
        for (int i = 0; i < eighthPattern.length; i++) {
            int stringNum = eighthPattern[i][0];
            int fret = eighthPattern[i][1];
            addSingleBeatNotes(factory, mm, measure, start + i * eighthTime, TGDuration.EIGHTH,
                    new int[][]{{stringNum, fret}});
        }
    }

    private static TGBeat addSingleBeatNotes(
            TGFactory factory,
            TGMeasureManager mm,
            TGMeasure measure,
            long start,
            int durationValue,
            int[][] stringFretPairs
    ) {
        TGBeat beat = factory.newBeat();
        beat.setStart(start);
        TGVoice voice = beat.getVoice(0);
        TGDuration duration = factory.newDuration();
        duration.setValue(durationValue);
        voice.setDuration(duration);
        for (int[] pair : stringFretPairs) {
            TGNote note = factory.newNote();
            note.setString(pair[0]);
            note.setValue(pair[1]);
            note.setVelocity(TGVelocities.DEFAULT);
            voice.addNote(note);
        }
        mm.addBeat(measure, beat);
        return beat;
    }

    private static TGChord createChord(TGFactory factory, String name, int[] fretsLowToHigh) {
        TGChord chord = factory.newChord(6);
        chord.setName(name);
        // TGChord string index 0 = 1st string (high E), index 5 = 6th string (low E)
        for (int i = 0; i < 6; i++) {
            int fret = fretsLowToHigh[5 - i];
            chord.addFretValue(i, fret);
        }
        return chord;
    }

    private static TGMarker createMarker(TGFactory factory, int measureNumber, String title, int r, int g, int b) {
        TGMarker marker = factory.newMarker();
        marker.setMeasure(measureNumber);
        marker.setTitle(title);
        TGColor color = factory.newColor();
        color.setR(r);
        color.setG(g);
        color.setB(b);
        marker.setColor(color);
        return marker;
    }
}
