package com.chordcraft.android.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Built-in Guitar Chord Voicings Library &amp; Strumming/Fingerpicking Patterns
 * for ChordCraft Android LLM Composition API (106+ voicings, aliases, and 7 strum patterns).
 */
public final class ChordsLibrary {

    /**
     * Represents a guitar chord voicing from String 1 (high E) to String 6 (low E).
     */
    public static final class ChordVoicing {
        public final String name;
        public final int firstFret;
        /** Fret per string from String 1 (high E) to String 6 (low E); -1 = muted/unplayed. */
        public final int[] strings;
        public final List<String> notes;

        public ChordVoicing(String name, int firstFret, int[] strings, List<String> notes) {
            this.name = name;
            this.firstFret = firstFret;
            this.strings = Arrays.copyOf(strings, strings.length);
            this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        }

        public ChordVoicing cloneWithName(String customName) {
            return new ChordVoicing(customName, firstFret, strings, notes);
        }

        public List<Integer> getStringsList() {
            List<Integer> list = new ArrayList<>(strings.length);
            for (int v : strings) {
                list.add(v);
            }
            return list;
        }
    }

    /**
     * One beat/step in a strumming or fingerpicking pattern.
     */
    public static final class StrumStep {
        public final String duration;
        public final String stroke;
        public final String arpeggioRole;
        public final boolean palmMute;

        public StrumStep(String duration, String stroke, String arpeggioRole, boolean palmMute) {
            this.duration = duration;
            this.stroke = stroke;
            this.arpeggioRole = arpeggioRole;
            this.palmMute = palmMute;
        }
    }

    /**
     * Resolved string/fret note for a single step in a chord progression.
     */
    public static final class ChordStepNote {
        public final int stringNumber;
        public final int fret;
        public final boolean palmMute;

        public ChordStepNote(int stringNumber, int fret, boolean palmMute) {
            this.stringNumber = stringNumber;
            this.fret = fret;
            this.palmMute = palmMute;
        }
    }

    public static final Map<String, ChordVoicing> CHORD_DICTIONARY = createChordMap();
    public static final Map<String, String> CHORD_ALIASES = createAliasMap();
    public static final Map<String, List<StrumStep>> STRUM_PATTERNS = createStrumPatternMap();

    private ChordsLibrary() {
    }

    private static void addChord(
            Map<String, ChordVoicing> map,
            String name,
            int firstFret,
            int[] strings,
            String... notes
    ) {
        map.put(name, new ChordVoicing(name, firstFret, strings, Arrays.asList(notes)));
    }

    private static Map<String, ChordVoicing> createChordMap() {
        Map<String, ChordVoicing> map = new LinkedHashMap<>();

        // Major Open & Barre Chords (17)
        addChord(map, "C", 1, new int[]{0, 1, 0, 2, 3, -1}, "C", "E", "G");
        addChord(map, "D", 1, new int[]{2, 3, 2, 0, -1, -1}, "D", "F#", "A");
        addChord(map, "E", 1, new int[]{0, 0, 1, 2, 2, 0}, "E", "G#", "B");
        addChord(map, "F", 1, new int[]{1, 1, 2, 3, 3, 1}, "F", "A", "C");
        addChord(map, "G", 1, new int[]{3, 0, 0, 0, 2, 3}, "G", "B", "D");
        addChord(map, "A", 1, new int[]{0, 2, 2, 2, 0, -1}, "A", "C#", "E");
        addChord(map, "B", 2, new int[]{2, 4, 4, 4, 2, -1}, "B", "D#", "F#");
        addChord(map, "Bb", 1, new int[]{1, 3, 3, 3, 1, -1}, "Bb", "D", "F");
        addChord(map, "A#", 1, new int[]{1, 3, 3, 3, 1, -1}, "A#", "D", "F");
        addChord(map, "C#", 4, new int[]{4, 6, 6, 6, 4, -1}, "C#", "E#", "G#");
        addChord(map, "Db", 4, new int[]{4, 6, 6, 6, 4, -1}, "Db", "F", "Ab");
        addChord(map, "Eb", 6, new int[]{6, 8, 8, 8, 6, -1}, "Eb", "G", "Bb");
        addChord(map, "D#", 6, new int[]{6, 8, 8, 8, 6, -1}, "D#", "G", "A#");
        addChord(map, "F#", 2, new int[]{2, 2, 3, 4, 4, 2}, "F#", "A#", "C#");
        addChord(map, "Gb", 2, new int[]{2, 2, 3, 4, 4, 2}, "Gb", "Bb", "Db");
        addChord(map, "Ab", 4, new int[]{4, 4, 5, 6, 6, 4}, "Ab", "C", "Eb");
        addChord(map, "G#", 4, new int[]{4, 4, 5, 6, 6, 4}, "G#", "B#", "D#");

        // Minor Chords (17)
        addChord(map, "Am", 1, new int[]{0, 1, 2, 2, 0, -1}, "A", "C", "E");
        addChord(map, "Bm", 2, new int[]{2, 3, 4, 4, 2, -1}, "B", "D", "F#");
        addChord(map, "Cm", 3, new int[]{3, 4, 5, 5, 3, -1}, "C", "Eb", "G");
        addChord(map, "Dm", 1, new int[]{1, 3, 2, 0, -1, -1}, "D", "F", "A");
        addChord(map, "Em", 1, new int[]{0, 0, 0, 2, 2, 0}, "E", "G", "B");
        addChord(map, "Fm", 1, new int[]{1, 1, 1, 3, 3, 1}, "F", "Ab", "C");
        addChord(map, "Gm", 3, new int[]{3, 3, 3, 5, 5, 3}, "G", "Bb", "D");
        addChord(map, "F#m", 2, new int[]{2, 2, 2, 4, 4, 2}, "F#", "A", "C#");
        addChord(map, "Gbm", 2, new int[]{2, 2, 2, 4, 4, 2}, "Gb", "Bbb", "Db");
        addChord(map, "G#m", 4, new int[]{4, 4, 4, 6, 6, 4}, "G#", "B", "D#");
        addChord(map, "Abm", 4, new int[]{4, 4, 4, 6, 6, 4}, "Ab", "Cb", "Eb");
        addChord(map, "Bbm", 1, new int[]{1, 2, 3, 3, 1, -1}, "Bb", "Db", "F");
        addChord(map, "A#m", 1, new int[]{1, 2, 3, 3, 1, -1}, "A#", "C#", "E#");
        addChord(map, "C#m", 4, new int[]{4, 5, 6, 6, 4, -1}, "C#", "E", "G#");
        addChord(map, "Dbm", 4, new int[]{4, 5, 6, 6, 4, -1}, "Db", "Fb", "Ab");
        addChord(map, "Ebm", 6, new int[]{6, 7, 8, 8, 6, -1}, "Eb", "Gb", "Bb");
        addChord(map, "D#m", 6, new int[]{6, 7, 8, 8, 6, -1}, "D#", "F#", "A#");

        // Dominant 7th Chords (12)
        addChord(map, "C7", 1, new int[]{0, 1, 3, 2, 3, -1}, "C", "E", "G", "Bb");
        addChord(map, "D7", 1, new int[]{2, 1, 2, 0, -1, -1}, "D", "F#", "A", "C");
        addChord(map, "E7", 1, new int[]{0, 0, 1, 0, 2, 0}, "E", "G#", "B", "D");
        addChord(map, "F7", 1, new int[]{1, 1, 2, 1, 3, 1}, "F", "A", "C", "Eb");
        addChord(map, "G7", 1, new int[]{1, 0, 0, 0, 2, 3}, "G", "B", "D", "F");
        addChord(map, "A7", 1, new int[]{0, 2, 0, 2, 0, -1}, "A", "C#", "E", "G");
        addChord(map, "B7", 1, new int[]{2, 0, 2, 1, 2, -1}, "B", "D#", "F#", "A");
        addChord(map, "Bb7", 1, new int[]{1, 3, 1, 3, 1, -1}, "Bb", "D", "F", "Ab");
        addChord(map, "F#7", 2, new int[]{2, 2, 3, 2, 4, 2}, "F#", "A#", "C#", "E");
        addChord(map, "G#7", 4, new int[]{4, 4, 5, 4, 6, 4}, "G#", "B#", "D#", "F#");
        addChord(map, "Eb7", 6, new int[]{6, 8, 6, 8, 6, -1}, "Eb", "G", "Bb", "Db");
        addChord(map, "Ab7", 4, new int[]{4, 4, 5, 4, 6, 4}, "Ab", "C", "Eb", "Gb");

        // Major 7th Chords (8)
        addChord(map, "Cmaj7", 1, new int[]{0, 0, 0, 2, 3, -1}, "C", "E", "G", "B");
        addChord(map, "Dmaj7", 1, new int[]{2, 2, 2, 0, -1, -1}, "D", "F#", "A", "C#");
        addChord(map, "Emaj7", 1, new int[]{0, 0, 1, 1, 2, 0}, "E", "G#", "B", "D#");
        addChord(map, "Fmaj7", 1, new int[]{0, 1, 2, 3, -1, -1}, "F", "A", "C", "E");
        addChord(map, "Gmaj7", 1, new int[]{2, 0, 0, 0, 2, 3}, "G", "B", "D", "F#");
        addChord(map, "Amaj7", 1, new int[]{0, 2, 1, 2, 0, -1}, "A", "C#", "E", "G#");
        addChord(map, "Bmaj7", 2, new int[]{2, 4, 3, 4, 2, -1}, "B", "D#", "F#", "A#");
        addChord(map, "Bbmaj7", 1, new int[]{1, 3, 2, 3, 1, -1}, "Bb", "D", "F", "A");

        // Minor 7th Chords (11)
        addChord(map, "Am7", 1, new int[]{0, 1, 0, 2, 0, -1}, "A", "C", "E", "G");
        addChord(map, "Bm7", 2, new int[]{2, 3, 2, 4, 2, -1}, "B", "D", "F#", "A");
        addChord(map, "Cm7", 3, new int[]{3, 4, 3, 5, 3, -1}, "C", "Eb", "G", "Bb");
        addChord(map, "Dm7", 1, new int[]{1, 1, 2, 0, -1, -1}, "D", "F", "A", "C");
        addChord(map, "Em7", 1, new int[]{0, 0, 0, 0, 2, 0}, "E", "G", "B", "D");
        addChord(map, "Fm7", 1, new int[]{1, 1, 1, 1, 3, 1}, "F", "Ab", "C", "Eb");
        addChord(map, "Gm7", 3, new int[]{3, 3, 3, 3, 5, 3}, "G", "Bb", "D", "F");
        addChord(map, "F#m7", 2, new int[]{2, 2, 2, 2, 4, 2}, "F#", "A", "C#", "E");
        addChord(map, "C#m7", 4, new int[]{4, 5, 4, 6, 4, -1}, "C#", "E", "G#", "B");
        addChord(map, "G#m7", 4, new int[]{4, 4, 4, 4, 6, 4}, "G#", "B", "D#", "F#");
        addChord(map, "Bbm7", 1, new int[]{1, 2, 1, 3, 1, -1}, "Bb", "Db", "F", "Ab");

        // Suspended Chords (10)
        addChord(map, "Csus2", 1, new int[]{3, 3, 0, -1, 3, -1}, "C", "D", "G");
        addChord(map, "Dsus2", 1, new int[]{0, 3, 2, 0, -1, -1}, "D", "E", "A");
        addChord(map, "Asus2", 1, new int[]{0, 0, 2, 2, 0, -1}, "A", "B", "E");
        addChord(map, "Esus4", 1, new int[]{0, 0, 2, 2, 2, 0}, "E", "A", "B");
        addChord(map, "Asus4", 1, new int[]{0, 3, 2, 2, 0, -1}, "A", "D", "E");
        addChord(map, "Dsus4", 1, new int[]{3, 3, 2, 0, -1, -1}, "D", "G", "A");
        addChord(map, "Gsus4", 1, new int[]{3, 1, 0, 0, -1, 3}, "G", "C", "D");
        addChord(map, "D7sus4", 1, new int[]{3, 1, 2, 0, -1, -1}, "D", "G", "A", "C");
        addChord(map, "E7sus4", 1, new int[]{0, 0, 2, 0, 2, 0}, "E", "A", "B", "D");
        addChord(map, "A7sus4", 1, new int[]{0, 3, 0, 2, 0, -1}, "A", "D", "E", "G");

        // Add9 & 9th Chords (7)
        addChord(map, "Cadd9", 1, new int[]{3, 3, 0, 2, 3, -1}, "C", "E", "G", "D");
        addChord(map, "Gadd9", 1, new int[]{3, 0, 2, 0, 0, 3}, "G", "B", "D", "A");
        addChord(map, "Dadd9", 1, new int[]{0, 3, 2, 0, -1, -1}, "D", "F#", "A", "E");
        addChord(map, "Cmaj9", 1, new int[]{0, 3, 0, 2, 3, -1}, "C", "E", "G", "B", "D");
        addChord(map, "Am9", 1, new int[]{0, 0, 5, 5, 0, -1}, "A", "C", "E", "G", "B");
        addChord(map, "Em9", 1, new int[]{2, 0, 0, 0, 2, 0}, "E", "G", "B", "D", "F#");
        addChord(map, "C9", 2, new int[]{3, 3, 3, 2, 3, -1}, "C", "E", "G", "Bb", "D");

        // Diminished, Half-Diminished & Augmented (8)
        addChord(map, "Cdim", 1, new int[]{-1, 4, 5, 4, 3, -1}, "C", "Eb", "Gb");
        addChord(map, "Ddim", 1, new int[]{1, 0, 1, 0, -1, -1}, "D", "F", "Ab");
        addChord(map, "Edim", 1, new int[]{0, 2, 0, 2, 1, 0}, "E", "G", "Bb");
        addChord(map, "Bdim", 1, new int[]{1, 3, 4, 3, 2, -1}, "B", "D", "F");
        addChord(map, "Bm7b5", 2, new int[]{-1, 3, 2, 3, 2, -1}, "B", "D", "F", "A");
        addChord(map, "Em7b5", 1, new int[]{0, 3, 0, 2, 1, 0}, "E", "G", "Bb", "D");
        addChord(map, "Caug", 1, new int[]{0, 1, 1, 2, 3, -1}, "C", "E", "G#");
        addChord(map, "Gaug", 1, new int[]{3, 0, 0, 1, 2, 3}, "G", "B", "D#");

        // Slash Chords (4)
        addChord(map, "D/F#", 1, new int[]{2, 3, 2, 0, 0, 2}, "D", "F#", "A");
        addChord(map, "C/G", 1, new int[]{0, 1, 0, 2, 3, 3}, "C", "E", "G");
        addChord(map, "G/B", 1, new int[]{3, 3, 0, 0, 2, -1}, "G", "B", "D");
        addChord(map, "Am/G", 1, new int[]{0, 1, 2, 2, 0, 3}, "A", "C", "E", "G");

        // Power Chords (Root + 5th) (12)
        addChord(map, "C5", 3, new int[]{-1, -1, -1, 5, 3, -1}, "C", "G");
        addChord(map, "C#5", 4, new int[]{-1, -1, -1, 6, 4, -1}, "C#", "G#");
        addChord(map, "D5", 5, new int[]{-1, -1, -1, 7, 5, -1}, "D", "A");
        addChord(map, "Eb5", 6, new int[]{-1, -1, -1, 8, 6, -1}, "Eb", "Bb");
        addChord(map, "E5", 1, new int[]{-1, -1, -1, 2, 2, 0}, "E", "B");
        addChord(map, "F5", 1, new int[]{-1, -1, -1, 3, 3, 1}, "F", "C");
        addChord(map, "F#5", 2, new int[]{-1, -1, -1, 4, 4, 2}, "F#", "C#");
        addChord(map, "G5", 3, new int[]{-1, -1, -1, 5, 5, 3}, "G", "D");
        addChord(map, "G#5", 4, new int[]{-1, -1, -1, 6, 6, 4}, "G#", "D#");
        addChord(map, "A5", 1, new int[]{-1, -1, 2, 2, 0, -1}, "A", "E");
        addChord(map, "Bb5", 1, new int[]{-1, -1, -1, 3, 1, -1}, "Bb", "F");
        addChord(map, "B5", 2, new int[]{-1, -1, -1, 4, 2, -1}, "B", "F#");

        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> createAliasMap() {
        Map<String, String> aliases = new LinkedHashMap<>();
        aliases.put("C#", "Db");
        aliases.put("D#", "Eb");
        aliases.put("F#", "Gb");
        aliases.put("G#", "Ab");
        aliases.put("A#", "Bb");
        aliases.put("CM", "C");
        aliases.put("DM", "D");
        aliases.put("EM", "E");
        aliases.put("FM", "F");
        aliases.put("GM", "G");
        aliases.put("AM", "A");
        aliases.put("BM", "B");
        aliases.put("CM7", "Cmaj7");
        aliases.put("DM7", "Dmaj7");
        aliases.put("EM7", "Emaj7");
        aliases.put("FM7", "Fmaj7");
        aliases.put("GM7", "Gmaj7");
        aliases.put("AM7", "Amaj7");
        aliases.put("BM7", "Bmaj7");
        aliases.put("Db5", "C#5");
        aliases.put("D#5", "Eb5");
        aliases.put("Gb5", "F#5");
        aliases.put("Ab5", "G#5");
        aliases.put("A#5", "Bb5");
        return Collections.unmodifiableMap(aliases);
    }

    private static Map<String, List<StrumStep>> createStrumPatternMap() {
        Map<String, List<StrumStep>> patterns = new LinkedHashMap<>();

        patterns.put("whole", Collections.singletonList(
                new StrumStep("whole", "down", null, false)
        ));

        patterns.put("half_half", Arrays.asList(
                new StrumStep("half", "down", null, false),
                new StrumStep("half", "down", null, false)
        ));

        patterns.put("quarter_4", Arrays.asList(
                new StrumStep("quarter", "down", null, false),
                new StrumStep("quarter", "down", null, false),
                new StrumStep("quarter", "down", null, false),
                new StrumStep("quarter", "down", null, false)
        ));

        patterns.put("down_down_up_down_up", Arrays.asList(
                new StrumStep("quarter", "down", null, false),
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false),
                new StrumStep("quarter", "down", null, false),
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false)
        ));

        patterns.put("eighth_8", Arrays.asList(
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false),
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false),
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false),
                new StrumStep("eighth", "down", null, false),
                new StrumStep("eighth", "up", null, false)
        ));

        patterns.put("folk_arpeggio", Arrays.asList(
                new StrumStep("eighth", null, "bass", false),
                new StrumStep("eighth", null, "3", false),
                new StrumStep("eighth", null, "2", false),
                new StrumStep("eighth", null, "1", false),
                new StrumStep("eighth", null, "2", false),
                new StrumStep("eighth", null, "3", false),
                new StrumStep("eighth", null, "1", false),
                new StrumStep("eighth", null, "2", false)
        ));

        patterns.put("metal_chug", Arrays.asList(
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true),
                new StrumStep("eighth", "down", null, true)
        ));

        return Collections.unmodifiableMap(patterns);
    }

    public static String normalizeChordName(String name) {
        if (name == null) {
            return "";
        }
        String cleaned = name.trim();
        String aliased = CHORD_ALIASES.get(cleaned);
        if (aliased != null) {
            return aliased;
        }
        if (cleaned.endsWith("min") && cleaned.length() > 3) {
            return cleaned.substring(0, cleaned.length() - 3) + "m";
        }
        if (cleaned.endsWith("maj") && cleaned.length() > 3) {
            return cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned;
    }

    public static ChordVoicing getChordInfo(String name) {
        if (name == null) {
            return null;
        }
        String cleaned = name.trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        ChordVoicing exact = CHORD_DICTIONARY.get(cleaned);
        if (exact != null) {
            return exact.cloneWithName(cleaned);
        }
        String norm = normalizeChordName(cleaned);
        ChordVoicing direct = CHORD_DICTIONARY.get(norm);
        if (direct != null) {
            return direct.cloneWithName(cleaned);
        }
        String lowerNorm = norm.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, ChordVoicing> entry : CHORD_DICTIONARY.entrySet()) {
            if (entry.getKey().toLowerCase(Locale.ROOT).equals(lowerNorm)) {
                return entry.getValue().cloneWithName(entry.getKey());
            }
        }
        return null;
    }

    public static List<String> listChords() {
        List<String> keys = new ArrayList<>(CHORD_DICTIONARY.keySet());
        Collections.sort(keys);
        return keys;
    }

    public static List<String> listStrumPatterns() {
        return new ArrayList<>(STRUM_PATTERNS.keySet());
    }

    public static List<StrumStep> getStrumPattern(String name) {
        if (name != null) {
            String trimmed = name.trim();
            List<StrumStep> found = STRUM_PATTERNS.get(trimmed);
            if (found != null) {
                return found;
            }
            List<StrumStep> fuzzy = STRUM_PATTERNS.get(trimmed.toLowerCase(Locale.ROOT)
                    .replace(' ', '_')
                    .replace('-', '_'));
            if (fuzzy != null) {
                return fuzzy;
            }
            // Common aliases used by the AI / API clients that do not match a pattern code 1:1.
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.contains("arpeggio") || lower.contains("fingerstyle") || lower.contains("travis")
                    || lower.contains("broken")) {
                return STRUM_PATTERNS.get("folk_arpeggio");
            }
            if (lower.contains("metal") || lower.contains("chug") || lower.contains("palm")) {
                return STRUM_PATTERNS.get("metal_chug");
            }
            if (lower.contains("eighth") || lower.contains("8th")) {
                return STRUM_PATTERNS.get("eighth_8");
            }
            if (lower.contains("quarter") || lower.contains("strum")) {
                return STRUM_PATTERNS.get("quarter_4");
            }
            if (lower.contains("whole") || lower.contains("letring") || lower.contains("let_ring")) {
                return STRUM_PATTERNS.get("whole");
            }
        }
        return STRUM_PATTERNS.get("down_down_up_down_up");
    }

    /**
     * Resolves which strings/frets are plucked for a {@link StrumStep}.
     */
    public static List<ChordStepNote> resolvePatternStepNotes(
            ChordVoicing chord,
            StrumStep step,
            int maxStringCount
    ) {
        int limit = Math.min(chord.strings.length, Math.max(1, maxStringCount));
        List<ChordStepNote> notes = new ArrayList<>();

        if (step.arpeggioRole != null && !step.arpeggioRole.isEmpty()) {
            if ("bass".equals(step.arpeggioRole)) {
                for (int i = limit - 1; i >= 0; i--) {
                    if (chord.strings[i] >= 0) {
                        notes.add(new ChordStepNote(i + 1, chord.strings[i], step.palmMute));
                        return notes;
                    }
                }
                return notes;
            }
            try {
                int desiredString = Integer.parseInt(step.arpeggioRole);
                if (desiredString >= 1 && desiredString <= limit) {
                    int idx = desiredString - 1;
                    if (chord.strings[idx] >= 0) {
                        notes.add(new ChordStepNote(desiredString, chord.strings[idx], step.palmMute));
                        return notes;
                    }
                    for (int offset = 1; offset < limit; offset++) {
                        if (idx - offset >= 0 && chord.strings[idx - offset] >= 0) {
                            notes.add(new ChordStepNote(idx - offset + 1, chord.strings[idx - offset], step.palmMute));
                            return notes;
                        }
                        if (idx + offset < limit && chord.strings[idx + offset] >= 0) {
                            notes.add(new ChordStepNote(idx + offset + 1, chord.strings[idx + offset], step.palmMute));
                            return notes;
                        }
                    }
                }
            } catch (NumberFormatException ignored) {
                return notes;
            }
            return notes;
        }

        for (int i = 0; i < limit; i++) {
            if (chord.strings[i] >= 0) {
                notes.add(new ChordStepNote(i + 1, chord.strings[i], step.palmMute));
            }
        }
        return notes;
    }
}
