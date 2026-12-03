package com.chordcraft.android;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.chordcraft.android.api.AsciiTabRenderer;
import com.chordcraft.android.core.ChordCraftDemoSong;

import org.junit.Test;

import app.tuxguitar.graphics.control.TGFactoryImpl;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;

public class AsciiTabRendererTest {

    @Test
    public void rendersSixStringTabForDemoSong() {
        TGSong song = ChordCraftDemoSong.createDemoSong(new TGSongManager(new TGFactoryImpl()));
        String ascii = AsciiTabRenderer.renderAsciiTab(song, 1, 1, 4);
        assertNotNull(ascii);
        assertTrue(ascii.contains("Track: 1"));
        assertTrue(ascii.contains("e|"));
        assertTrue(ascii.contains("E|"));
        assertTrue(ascii.contains("M1"));
    }

    @Test
    public void reportsMissingTrackInsteadOfCrashing() {
        TGSong song = ChordCraftDemoSong.createDemoSong(new TGSongManager(new TGFactoryImpl()));
        String ascii = AsciiTabRenderer.renderAsciiTab(song, 99, 1, 4);
        assertTrue(ascii.contains("not found"));
    }

    @Test
    public void clampsOutOfRangeMeasureWindow() {
        TGSong song = ChordCraftDemoSong.createDemoSong(new TGSongManager(new TGFactoryImpl()));
        String ascii = AsciiTabRenderer.renderAsciiTab(song, 1, 999, 1000);
        assertTrue(ascii.contains("No measures found"));
    }
}
