package com.chordcraft.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.chordcraft.android.core.ChordCraftDocumentStore;

import org.junit.Test;

import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/** Verifies the snapshot based undo/redo history of the document store. */
public class ChordCraftDocumentStoreTest {

    @Test
    public void undoAndRedoRestoreBeatContent() {
        ChordCraftDocumentStore store = ChordCraftDocumentStore.getInstance();
        store.loadDemoSong();
        assertFalse(store.canUndo());
        assertFalse(store.canRedo());

        TGTrack track = store.getActiveTrack();
        assertNotNull(track);
        TGMeasure measure = track.getMeasure(0);
        int beatsBefore = measure.countBeats();
        assertTrue(beatsBefore > 0);

        measure.getBeats().clear();
        store.markEdited(true);
        assertEquals(0, track.getMeasure(0).countBeats());
        assertTrue(store.canUndo());

        assertTrue(store.undo());
        assertEquals(beatsBefore, store.getActiveTrack().getMeasure(0).countBeats());
        assertTrue(store.canRedo());

        assertTrue(store.redo());
        assertEquals(0, store.getActiveTrack().getMeasure(0).countBeats());
    }

    @Test
    public void loadingASongClearsHistory() {
        ChordCraftDocumentStore store = ChordCraftDocumentStore.getInstance();
        store.loadDemoSong();
        store.getActiveTrack().getMeasure(0).getBeats().clear();
        store.markEdited(true);
        assertTrue(store.canUndo());

        store.loadDemoSong();
        assertFalse(store.canUndo());
        assertFalse(store.canRedo());
    }

    @Test
    public void setSongResetsCaretAndDirtyFlag() {
        ChordCraftDocumentStore store = ChordCraftDocumentStore.getInstance();
        store.loadDemoSong();
        store.setCaret(3, 1, 2, 0);
        assertEquals(3, store.getMeasureNumber());
        assertEquals(2, store.getStringNumber());

        TGSong demoSong = store.getSong();
        store.setSong(demoSong, "renamed.tg");
        assertEquals(1, store.getMeasureNumber());
        assertEquals(0, store.getBeatIndex());
        assertEquals("renamed.tg", store.getCurrentFileName());
        assertFalse(store.isDirty());
    }
}
