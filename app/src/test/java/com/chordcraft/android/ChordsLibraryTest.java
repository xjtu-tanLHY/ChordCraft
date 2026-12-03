package com.chordcraft.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.chordcraft.android.api.ChordsLibrary;

import org.junit.Test;

import java.util.List;

public class ChordsLibraryTest {

    @Test
    public void resolvesCommonChordVoicings() {
        ChordsLibrary.ChordVoicing am = ChordsLibrary.getChordInfo("Am");
        assertNotNull(am);
        assertEquals(6, am.strings.length);
        assertEquals(0, am.strings[0]);
        assertEquals(1, am.strings[1]);

        ChordsLibrary.ChordVoicing unknown = ChordsLibrary.getChordInfo("Xyz13");
        assertNull(unknown);
    }

    @Test
    public void resolvesAliasesAndCaseInsensitiveNames() {
        assertNotNull(ChordsLibrary.getChordInfo("amin"));
        assertNotNull(ChordsLibrary.getChordInfo("cmaj"));
        assertNotNull(ChordsLibrary.getChordInfo("am7"));
        assertEquals("Am", ChordsLibrary.normalizeChordName("Amin"));
    }

    @Test
    public void strumPatternAliasesResolveToRealPatterns() {
        List<ChordsLibrary.StrumStep> arpeggio = ChordsLibrary.getStrumPattern("arpeggio");
        assertNotNull(arpeggio);
        assertTrue("arpeggio should map to the folk arpeggio pattern",
                hasArpeggioRole(arpeggio));

        List<ChordsLibrary.StrumStep> fingerstyle = ChordsLibrary.getStrumPattern("Fingerstyle");
        assertTrue(hasArpeggioRole(fingerstyle));

        List<ChordsLibrary.StrumStep> metal = ChordsLibrary.getStrumPattern("metal chug");
        assertNotNull(metal);
        assertTrue(metal.get(0).palmMute);

        List<ChordsLibrary.StrumStep> exact = ChordsLibrary.getStrumPattern("down_down_up_down_up");
        assertNotNull(exact);
        assertFalse(hasArpeggioRole(exact));
    }

    @Test
    public void arpeggioStepNotesStayInsideTrackRange() {
        ChordsLibrary.ChordVoicing c = ChordsLibrary.getChordInfo("C");
        assertNotNull(c);
        ChordsLibrary.StrumStep step = new ChordsLibrary.StrumStep("eighth", null, "bass", false);
        List<ChordsLibrary.ChordStepNote> notes = ChordsLibrary.resolvePatternStepNotes(c, step, 6);
        assertEquals(1, notes.size());
        assertTrue(notes.get(0).stringNumber >= 1 && notes.get(0).stringNumber <= 6);

        // A 4 string bass must never produce a string number above 4.
        List<ChordsLibrary.ChordStepNote> bass = ChordsLibrary.resolvePatternStepNotes(c,
                new ChordsLibrary.StrumStep("eighth", null, "1", false), 4);
        for (ChordsLibrary.ChordStepNote n : bass) {
            assertTrue(n.stringNumber <= 4);
        }
    }

    private static boolean hasArpeggioRole(List<ChordsLibrary.StrumStep> pattern) {
        for (ChordsLibrary.StrumStep s : pattern) {
            if (s.arpeggioRole != null) {
                return true;
            }
        }
        return false;
    }
}
