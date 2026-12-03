package com.chordcraft.android.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMarker;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.song.models.effects.TGEffectBend;

/**
 * ASCII Guitar Tablature Renderer for ChordCraft Android.
 * Matches {@code tuxguitar_mcp/ascii_tab.py} layout: 2 measures/line, chord &amp; marker headers,
 * string labels, bend (b), slide (/), hammer (h), vibrato (~), harmonic (&lt;n&gt;),
 * ghost ((n)), dead (x), and P.M. palm-mute line.
 */
public final class AsciiTabRenderer {

    private static final String[] GUITAR_6_NAMES = {"e", "B", "G", "D", "A", "E"};
    private static final String[] BASS_4_NAMES = {"G", "D", "A", "E"};
    private static final String[] BASS_5_NAMES = {"G", "D", "A", "E", "B"};
    private static final String[] GUITAR_7_NAMES = {"e", "B", "G", "D", "A", "E", "B"};
    private static final String[] NOTE_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private static final class BeatColumn {
        String chord = "";
        final Map<Integer, String> stringCells = new HashMap<>();
        boolean hasPalmMute = false;
        int width = 4;
    }

    private AsciiTabRenderer() {
    }

    public static String renderAsciiTab(TGSong song, int trackNumber, int startMeasure, int endMeasure) {
        return renderAsciiTab(song, trackNumber, startMeasure, Integer.valueOf(endMeasure), 2);
    }

    public static String renderAsciiTab(
            TGSong song,
            int trackNumber,
            int startMeasure,
            Integer endMeasure,
            int measuresPerLine
    ) {
        if (song == null || song.countTracks() == 0) {
            return "Song has no tracks.";
        }
        TGTrack targetTrack = null;
        for (int i = 0; i < song.countTracks(); i++) {
            TGTrack t = song.getTrack(i);
            if (t.getNumber() == trackNumber) {
                targetTrack = t;
                break;
            }
        }
        if (targetTrack == null) {
            return "Track " + trackNumber + " not found (available: 1.." + song.countTracks() + ").";
        }
        return renderTrackAsciiTab(targetTrack, startMeasure, endMeasure, measuresPerLine);
    }

    public static String renderAllTracksAsciiTab(
            TGSong song,
            int startMeasure,
            Integer endMeasure,
            int measuresPerLine
    ) {
        if (song == null || song.countTracks() == 0) {
            return "Song has no tracks.";
        }
        List<String> sections = new ArrayList<>();
        String title = (song.getName() != null && !song.getName().isEmpty()) ? song.getName() : "Untitled";
        String artist = (song.getArtist() != null && !song.getArtist().isEmpty()) ? " - " + song.getArtist() : "";
        sections.add(title + artist);
        sections.add("");
        for (int i = 0; i < song.countTracks(); i++) {
            sections.add(renderTrackAsciiTab(song.getTrack(i), startMeasure, endMeasure, measuresPerLine));
        }
        return String.join("\n", sections);
    }

    public static String renderTrackAsciiTab(
            TGTrack track,
            int startMeasure,
            Integer endMeasure,
            int measuresPerLine
    ) {
        int totalM = track.countMeasures();
        if (totalM == 0) {
            return "Track '" + track.getName() + "' has no measures.";
        }

        int startIdx = Math.max(1, startMeasure) - 1;
        int clampedEnd = endMeasure != null ? Math.min(totalM, endMeasure) : totalM;
        if (startIdx >= clampedEnd) {
            return "No measures found in range " + startMeasure + ".." + (endMeasure != null ? endMeasure : totalM) + ".";
        }

        List<TGMeasure> selectedMeasures = new ArrayList<>();
        for (int i = startIdx; i < clampedEnd; i++) {
            selectedMeasures.add(track.getMeasure(i));
        }

        int numStrings = Math.max(1, track.stringCount());
        int[] tuningValues = new int[track.getStrings().size()];
        for (int i = 0; i < track.getStrings().size(); i++) {
            TGString str = track.getStrings().get(i);
            tuningValues[i] = str.getValue();
        }
        String[] stringLabels = tuningValues.length > 0 ? getStringLabels(tuningValues) : GUITAR_6_NAMES;
        int safePerLine = Math.max(1, measuresPerLine);

        List<String> outputLines = new ArrayList<>();
        outputLines.add("Track: " + track.getNumber() + ". " + track.getName()
                + " (Tuning: " + String.join(" ", stringLabels) + ")");
        outputLines.add(repeatChar('=', 70));

        for (int chunkStart = 0; chunkStart < selectedMeasures.size(); chunkStart += safePerLine) {
            int chunkEnd = Math.min(selectedMeasures.size(), chunkStart + safePerLine);
            List<TGMeasure> chunk = selectedMeasures.subList(chunkStart, chunkEnd);

            List<String> headerParts = new ArrayList<>();
            List<String> chordParts = new ArrayList<>();
            List<List<String>> stringParts = new ArrayList<>();
            for (int s = 0; s < numStrings; s++) {
                stringParts.add(new ArrayList<>());
            }
            List<String> pmParts = new ArrayList<>();

            for (TGMeasure m : chunk) {
                String mNumStr = "M" + m.getNumber();
                TGMarker marker = m.getMarker();
                if (marker != null && marker.getTitle() != null && !marker.getTitle().isEmpty()) {
                    mNumStr += " [" + marker.getTitle() + "]";
                }

                List<TGBeat> beats = m.getBeats();
                if (beats.isEmpty()) {
                    int slotWidth = Math.max(16, mNumStr.length() + 2);
                    headerParts.add(padRight(mNumStr, slotWidth, ' '));
                    chordParts.add(repeatChar(' ', slotWidth));
                    for (int s = 0; s < numStrings; s++) {
                        stringParts.get(s).add(repeatChar('-', slotWidth));
                    }
                    pmParts.add(repeatChar(' ', slotWidth));
                    continue;
                }

                List<BeatColumn> beatCols = new ArrayList<>();
                for (TGBeat b : beats) {
                    BeatColumn col = new BeatColumn();
                    if (b.getChord() != null && b.getChord().getName() != null && !b.getChord().getName().isEmpty()) {
                        col.chord = b.getChord().getName();
                    } else if (b.getText() != null && b.getText().getValue() != null && !b.getText().getValue().isEmpty()) {
                        col.chord = b.getText().getValue();
                    }

                    int maxCellLen = Math.max(col.chord.length(), 1);
                    List<TGNote> beatNotes = collectBeatNotes(b);
                    for (TGNote n : beatNotes) {
                        String cell = formatNoteCell(n);
                        col.stringCells.put(n.getString(), cell);
                        if (cell.length() > maxCellLen) {
                            maxCellLen = cell.length();
                        }
                        if (n.getEffect().isPalmMute()) {
                            col.hasPalmMute = true;
                        }
                    }
                    if (col.hasPalmMute && maxCellLen < 4) {
                        maxCellLen = 4;
                    }
                    col.width = Math.max(maxCellLen + 2, 4);
                    beatCols.add(col);
                }

                StringBuilder mChordStr = new StringBuilder();
                StringBuilder[] mStringStrs = new StringBuilder[numStrings];
                for (int s = 0; s < numStrings; s++) {
                    mStringStrs[s] = new StringBuilder();
                }
                StringBuilder mPmStr = new StringBuilder();

                for (BeatColumn bCol : beatCols) {
                    int w = bCol.width;
                    mChordStr.append(padRight(bCol.chord, w, ' '));
                    mPmStr.append(bCol.hasPalmMute ? padRight("P.M.", w, ' ') : repeatChar(' ', w));

                    for (int sIdx = 0; sIdx < numStrings; sIdx++) {
                        int sNum = sIdx + 1;
                        String cell = bCol.stringCells.get(sNum);
                        if (cell != null && !cell.isEmpty()) {
                            int fillLen = Math.max(0, w - cell.length() - 1);
                            mStringStrs[sIdx].append('-').append(cell).append(repeatChar('-', fillLen));
                        } else {
                            mStringStrs[sIdx].append(repeatChar('-', w));
                        }
                    }
                }

                int totalMWidth = Math.max(mStringStrs[0].length(), mNumStr.length());
                if (totalMWidth > mStringStrs[0].length()) {
                    int extra = totalMWidth - mStringStrs[0].length();
                    for (int sIdx = 0; sIdx < numStrings; sIdx++) {
                        mStringStrs[sIdx].append(repeatChar('-', extra));
                    }
                }

                headerParts.add(padRight(mNumStr, totalMWidth, ' '));
                chordParts.add(padRight(mChordStr.toString(), totalMWidth, ' '));
                for (int sIdx = 0; sIdx < numStrings; sIdx++) {
                    stringParts.get(sIdx).add(mStringStrs[sIdx].toString());
                }
                pmParts.add(padRight(mPmStr.toString(), totalMWidth, ' '));
            }

            outputLines.add("   " + String.join("  ", headerParts));
            boolean hasAnyChord = false;
            for (String cp : chordParts) {
                if (!cp.trim().isEmpty()) {
                    hasAnyChord = true;
                    break;
                }
            }
            if (hasAnyChord) {
                outputLines.add("   " + String.join("  ", chordParts));
            }

            for (int sIdx = 0; sIdx < numStrings; sIdx++) {
                String labelText = sIdx < stringLabels.length ? stringLabels[sIdx] : String.valueOf(sIdx + 1);
                String label = padLeft(labelText, 2, ' ');
                String joinedRow = String.join("|", stringParts.get(sIdx));
                outputLines.add(label + "|" + joinedRow + "|");
            }

            boolean hasAnyPm = false;
            for (String pp : pmParts) {
                if (!pp.trim().isEmpty()) {
                    hasAnyPm = true;
                    break;
                }
            }
            if (hasAnyPm) {
                outputLines.add("   " + String.join("  ", pmParts));
            }
            outputLines.add("");
        }

        return String.join("\n", outputLines);
    }

    public static String formatNoteCell(TGNote note) {
        TGNoteEffect eff = note.getEffect();
        if (note.getValue() < 0 || eff.isDeadNote()) {
            return "x";
        }
        String s = String.valueOf(note.getValue());
        if (eff.isHarmonic()) {
            s = "<" + s + ">";
        }
        if (eff.isGhostNote()) {
            s = "(" + s + ")";
        }
        if (eff.isBend() && eff.getBend() != null) {
            int maxVal = 0;
            for (TGEffectBend.BendPoint pt : eff.getBend().getPoints()) {
                if (pt.getValue() > maxVal) {
                    maxVal = pt.getValue();
                }
            }
            int semitones = Math.max(1, Math.round((float) maxVal / TGEffectBend.SEMITONE_LENGTH));
            int target = note.getValue() + semitones;
            s = s + "b" + target;
        } else if (eff.isSlide()) {
            s = s + "/";
        } else if (eff.isHammer()) {
            s = s + "h";
        } else if (eff.isVibrato()) {
            s = s + "~";
        }
        return s;
    }

    public static String[] getStringLabels(int[] tuning) {
        int count = tuning.length;
        if (count == 6) {
            if (Arrays.equals(tuning, new int[]{64, 59, 55, 50, 45, 40})) {
                return Arrays.copyOf(GUITAR_6_NAMES, GUITAR_6_NAMES.length);
            }
            if (Arrays.equals(tuning, new int[]{64, 59, 55, 50, 45, 38})) {
                return new String[]{"e", "B", "G", "D", "A", "D"};
            }
        } else if (count == 4) {
            if (Arrays.equals(tuning, new int[]{43, 38, 33, 28})) {
                return Arrays.copyOf(BASS_4_NAMES, BASS_4_NAMES.length);
            }
        } else if (count == 5) {
            if (Arrays.equals(tuning, new int[]{43, 38, 33, 28, 23})) {
                return Arrays.copyOf(BASS_5_NAMES, BASS_5_NAMES.length);
            }
        } else if (count == 7) {
            if (Arrays.equals(tuning, new int[]{64, 59, 55, 50, 45, 40, 35})) {
                return Arrays.copyOf(GUITAR_7_NAMES, GUITAR_7_NAMES.length);
            }
        }
        String[] labels = new String[count];
        for (int i = 0; i < count; i++) {
            int idx = ((tuning[i] % 12) + 12) % 12;
            labels[i] = NOTE_NAMES[idx];
        }
        return labels;
    }

    private static List<TGNote> collectBeatNotes(TGBeat beat) {
        List<TGNote> notes = new ArrayList<>();
        Set<Integer> usedStrings = new HashSet<>();
        for (int v = 0; v < beat.countVoices(); v++) {
            TGVoice voice = beat.getVoice(v);
            if (voice == null || voice.isEmpty()) {
                continue;
            }
            for (TGNote note : voice.getNotes()) {
                if (usedStrings.add(note.getString())) {
                    notes.add(note);
                }
            }
        }
        return notes;
    }

    private static String repeatChar(char ch, int count) {
        if (count <= 0) {
            return "";
        }
        char[] buf = new char[count];
        Arrays.fill(buf, ch);
        return new String(buf);
    }

    private static String padRight(String text, int width, char fill) {
        if (text.length() >= width) {
            return text;
        }
        return text + repeatChar(fill, width - text.length());
    }

    private static String padLeft(String text, int width, char fill) {
        if (text.length() >= width) {
            return text;
        }
        return repeatChar(fill, width - text.length()) + text;
    }
}
