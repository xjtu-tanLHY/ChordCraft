package com.chordcraft.android.core;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.undo.TGUndoableManager;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.plugin.TGPluginManager;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central document store for ChordCraft Android.
 * Wraps TuxGuitar's TGContext, TGSongManager, TGActionManager, TGUndoableManager,
 * TGDocumentContextAttributes, caret/track selection, and reactive revision listeners.
 */
public class ChordCraftDocumentStore {

    public interface DocumentListener {
        default void onDocumentChanged(int songVersion, int revision) {}
        default void onCaretChanged(int measureNumber, int beatIndex, int stringNumber, int voiceIndex, int activeTrackNumber) {}
        default void onPlaybackRevisionChanged(int playbackRevision) {}
    }

    private static volatile ChordCraftDocumentStore instance;

    private final TGContext tgContext;
    private final TGDocumentManager documentManager;
    private final TGActionManager actionManager;
    private final TGUndoableManager undoableManager;
    private final List<DocumentListener> listeners = new CopyOnWriteArrayList<>();

    private int songVersion = 1;
    private int revision = 1;
    private int playbackRevision = 1;

    private int activeTrackNumber = 1;
    private int measureNumber = 1;
    private int beatIndex = 0;
    private int stringNumber = 1;
    private int voiceIndex = 0;

    private String currentFileName = "Midnight Fingerstyle.tg";
    private boolean dirty = false;

    public static ChordCraftDocumentStore getInstance() {
        if (instance == null) {
            synchronized (ChordCraftDocumentStore.class) {
                if (instance == null) {
                    instance = new ChordCraftDocumentStore();
                }
            }
        }
        return instance;
    }

    public ChordCraftDocumentStore() {
        this.tgContext = new TGContext();
        this.documentManager = TGDocumentManager.getInstance(this.tgContext);
        this.actionManager = TGActionManager.getInstance(this.tgContext);
        this.undoableManager = TGUndoableManager.getInstance(this.tgContext);

        this.actionManager.setActionContextFactory(() -> createActionContext());

        // Connect TuxGuitar format plugins registered via META-INF/services
        TGPluginManager.getInstance(this.tgContext).connectEnabled();

        loadDemoSong();
    }

    public TGContext getTgContext() {
        return this.tgContext;
    }

    public TGSongManager getSongManager() {
        return this.documentManager.getSongManager();
    }

    public TGActionManager getActionManager() {
        return this.actionManager;
    }

    public TGUndoableManager getUndoableManager() {
        return this.undoableManager;
    }

    public TGSong getSong() {
        return this.documentManager.getSong();
    }

    public synchronized void setSong(TGSong song, String fileName) {
        if (song == null) {
            return;
        }
        this.documentManager.setSong(song);
        this.undoableManager.discardAllEdits();
        this.activeTrackNumber = 1;
        this.measureNumber = 1;
        this.beatIndex = 0;
        this.stringNumber = 1;
        this.voiceIndex = 0;
        this.currentFileName = fileName != null ? fileName : "Untitled.tg";
        this.dirty = false;
        this.songVersion++;
        this.revision++;
        this.playbackRevision++;
        clampCaretToSong();
        notifyDocumentChanged();
        notifyCaretChanged();
        notifyPlaybackRevisionChanged();
    }

    public void loadDemoSong() {
        TGSong demo = ChordCraftDemoSong.createDemoSong(getSongManager());
        setSong(demo, "Midnight Fingerstyle.tg");
    }

    public void newEmptySong(String title) {
        TGSong song = getSongManager().newSong();
        if (title != null && !title.isEmpty()) {
            song.setName(title);
        }
        setSong(song, (title != null && !title.isEmpty() ? title : "Untitled") + ".tg");
    }

    public TGActionContext createActionContext() {
        TGActionContext ctx = new TGActionContext() {
        };
        TGSong song = getSong();
        TGTrack track = getActiveTrack();
        TGMeasure measure = getCurrentMeasure();
        TGMeasureHeader header = measure != null ? measure.getHeader() : null;
        TGBeat beat = getCurrentBeat();
        TGVoice voice = beat != null ? beat.getVoice(this.voiceIndex) : null;
        TGString string = (track != null && this.stringNumber >= 1 && this.stringNumber <= track.stringCount())
                ? track.getString(this.stringNumber)
                : null;
        TGDuration duration = voice != null ? voice.getDuration() : getSongManager().getFactory().newDuration();

        ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG_MANAGER, getSongManager());
        ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, song);
        if (track != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, track);
        }
        if (header != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_HEADER, header);
        }
        if (measure != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_MEASURE, measure);
        }
        if (beat != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_BEAT, beat);
        }
        if (voice != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_VOICE, voice);
        }
        if (string != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_STRING, string);
        }
        if (duration != null) {
            ctx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_DURATION, duration);
        }
        return ctx;
    }

    public synchronized void executeAction(String actionId, TGActionContext actionContext) throws TGActionException {
        this.actionManager.execute(actionId, actionContext != null ? actionContext : createActionContext());
        markEdited(true);
    }

    public synchronized void markEdited(boolean affectsPlayback) {
        this.dirty = true;
        this.revision++;
        if (affectsPlayback) {
            this.playbackRevision++;
        }
        clampCaretToSong();
        notifyDocumentChanged();
        if (affectsPlayback) {
            notifyPlaybackRevisionChanged();
        }
    }

    public synchronized boolean undo() {
        if (!this.undoableManager.canUndo()) {
            return false;
        }
        try {
            this.undoableManager.undo(createActionContext());
            markEdited(true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public synchronized boolean redo() {
        if (!this.undoableManager.canRedo()) {
            return false;
        }
        try {
            this.undoableManager.redo(createActionContext());
            markEdited(true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean canUndo() {
        return this.undoableManager.canUndo();
    }

    public boolean canRedo() {
        return this.undoableManager.canRedo();
    }

    public synchronized void setCaret(int measureNumber, int beatIndex, int stringNumber, int voiceIndex) {
        this.measureNumber = Math.max(1, measureNumber);
        this.beatIndex = Math.max(0, beatIndex);
        this.stringNumber = Math.max(1, stringNumber);
        this.voiceIndex = (voiceIndex == 1) ? 1 : 0;
        clampCaretToSong();
        notifyCaretChanged();
    }

    public synchronized void setActiveTrackNumber(int trackNumber) {
        TGSong song = getSong();
        if (song != null && song.countTracks() > 0) {
            this.activeTrackNumber = Math.max(1, Math.min(trackNumber, song.countTracks()));
            clampCaretToSong();
            notifyCaretChanged();
        }
    }

    public TGTrack getActiveTrack() {
        TGSong song = getSong();
        if (song == null || song.countTracks() == 0) {
            return null;
        }
        TGTrack track = getSongManager().getTrack(song, this.activeTrackNumber);
        return track != null ? track : song.getTrack(0);
    }

    public TGMeasure getCurrentMeasure() {
        TGTrack track = getActiveTrack();
        if (track == null || track.countMeasures() == 0) {
            return null;
        }
        int idx = Math.max(0, Math.min(this.measureNumber - 1, track.countMeasures() - 1));
        return track.getMeasure(idx);
    }

    public TGBeat getCurrentBeat() {
        TGMeasure measure = getCurrentMeasure();
        if (measure == null || measure.countBeats() == 0) {
            return null;
        }
        int idx = Math.max(0, Math.min(this.beatIndex, measure.countBeats() - 1));
        return measure.getBeat(idx);
    }

    public TGVoice getCurrentVoice() {
        TGBeat beat = getCurrentBeat();
        return beat != null ? beat.getVoice(this.voiceIndex) : null;
    }

    public TGString getCurrentString() {
        TGTrack track = getActiveTrack();
        if (track == null || track.stringCount() == 0) {
            return null;
        }
        int s = Math.max(1, Math.min(this.stringNumber, track.stringCount()));
        return track.getString(s);
    }

    private void clampCaretToSong() {
        TGSong song = getSong();
        if (song == null || song.countTracks() == 0) {
            this.activeTrackNumber = 1;
            this.measureNumber = 1;
            this.beatIndex = 0;
            this.stringNumber = 1;
            return;
        }
        if (this.activeTrackNumber < 1 || this.activeTrackNumber > song.countTracks()) {
            this.activeTrackNumber = 1;
        }
        TGTrack track = getActiveTrack();
        if (track != null) {
            if (track.countMeasures() > 0) {
                this.measureNumber = Math.max(1, Math.min(this.measureNumber, track.countMeasures()));
                TGMeasure m = track.getMeasure(this.measureNumber - 1);
                if (m.countBeats() > 0) {
                    this.beatIndex = Math.max(0, Math.min(this.beatIndex, m.countBeats() - 1));
                } else {
                    this.beatIndex = 0;
                }
            } else {
                this.measureNumber = 1;
                this.beatIndex = 0;
            }
            if (track.stringCount() > 0) {
                this.stringNumber = Math.max(1, Math.min(this.stringNumber, track.stringCount()));
            } else {
                this.stringNumber = 1;
            }
        }
    }

    public int getSongVersion() {
        return this.songVersion;
    }

    public int getRevision() {
        return this.revision;
    }

    public int getPlaybackRevision() {
        return this.playbackRevision;
    }

    public int getActiveTrackNumber() {
        return this.activeTrackNumber;
    }

    public int getMeasureNumber() {
        return this.measureNumber;
    }

    public int getBeatIndex() {
        return this.beatIndex;
    }

    public int getStringNumber() {
        return this.stringNumber;
    }

    public int getVoiceIndex() {
        return this.voiceIndex;
    }

    public String getCurrentFileName() {
        return this.currentFileName;
    }

    public void setCurrentFileName(String currentFileName) {
        this.currentFileName = currentFileName;
    }

    public boolean isDirty() {
        return this.dirty;
    }

    public void clearDirty() {
        this.dirty = false;
    }

    public void addListener(DocumentListener listener) {
        if (listener != null && !this.listeners.contains(listener)) {
            this.listeners.add(listener);
        }
    }

    public void removeListener(DocumentListener listener) {
        this.listeners.remove(listener);
    }

    private void notifyDocumentChanged() {
        for (DocumentListener l : this.listeners) {
            l.onDocumentChanged(this.songVersion, this.revision);
        }
    }

    private void notifyCaretChanged() {
        for (DocumentListener l : this.listeners) {
            l.onCaretChanged(this.measureNumber, this.beatIndex, this.stringNumber, this.voiceIndex, this.activeTrackNumber);
        }
    }

    private void notifyPlaybackRevisionChanged() {
        for (DocumentListener l : this.listeners) {
            l.onPlaybackRevisionChanged(this.playbackRevision);
        }
    }
}
