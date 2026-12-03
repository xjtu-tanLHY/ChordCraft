package com.chordcraft.android.ui.panels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.api.ChordsLibrary;
import com.chordcraft.android.audio.ChordCraftPlaybackBridge;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacSegmentedControlView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.Arrays;
import java.util.List;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChord;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVelocities;
import app.tuxguitar.song.models.TGVoice;

/**
 * Interactive 24-fret guitar neck, Duration bar, and Quick Chord strip
 * with real-time previewNote audio feedback.
 */
public class FretboardChordPanelView extends LinearLayout implements
        ChordCraftDocumentStore.DocumentListener,
        AppI18n.Listener {

    private static final int FRET_COUNT = 24;
    private static final int[] DURATION_VALUES = {
            TGDuration.WHOLE, TGDuration.HALF, TGDuration.QUARTER,
            TGDuration.EIGHTH, TGDuration.SIXTEENTH, TGDuration.THIRTY_SECOND
    };
    private static final String[] DURATION_LABELS = {"1", "1/2", "1/4", "1/8", "1/16", "1/32"};
    private static final String[] QUICK_CHORDS = {
            "C", "D", "E", "F", "G", "A", "Am", "Bm", "Dm", "Em", "G7", "C7", "D7", "Cmaj7", "Fmaj7"
    };

    private final ChordCraftDocumentStore store;
    private final ChordCraftPlaybackBridge playbackBridge;

    private final LinearLayout durationBar;
    private final LinearLayout chordStrip;
    private final MacSegmentedControlView chordModeControl;
    private final FretboardNeckView neckView;

    private String chordMode = "strum";

    public FretboardChordPanelView(Context context, ChordCraftDocumentStore store, ChordCraftPlaybackBridge playbackBridge) {
        this(context, null, store, playbackBridge);
    }

    public FretboardChordPanelView(
            Context context,
            AttributeSet attrs,
            ChordCraftDocumentStore store,
            ChordCraftPlaybackBridge playbackBridge
    ) {
        super(context, attrs);
        this.store = store;
        this.playbackBridge = playbackBridge;
        setOrientation(VERTICAL);
        setBackgroundColor(MacOSTheme.Colors.MID_GREY);
        int pad = MacOSTheme.dpInt(context, MacOSTheme.Spacing.MD_DP);
        setPadding(pad, pad, pad, pad);

        // Duration bar
        HorizontalScrollView durScroll = new HorizontalScrollView(context);
        durScroll.setHorizontalScrollBarEnabled(false);
        durationBar = new LinearLayout(context);
        durationBar.setOrientation(HORIZONTAL);
        durationBar.setGravity(Gravity.CENTER_VERTICAL);
        durScroll.addView(durationBar);
        addView(durScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Quick Chord strip
        LinearLayout chordHeader = new LinearLayout(context);
        chordHeader.setOrientation(HORIZONTAL);
        chordHeader.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams chLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        chLp.topMargin = MacOSTheme.dpInt(context, 8);

        chordModeControl = new MacSegmentedControlView(context);
        chordModeControl.setOnSelectListener(id -> chordMode = id);
        chordHeader.addView(chordModeControl);

        HorizontalScrollView chordScroll = new HorizontalScrollView(context);
        chordScroll.setHorizontalScrollBarEnabled(false);
        chordStrip = new LinearLayout(context);
        chordStrip.setOrientation(HORIZONTAL);
        chordScroll.addView(chordStrip);
        LayoutParams csLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        csLp.leftMargin = MacOSTheme.dpInt(context, 8);
        chordHeader.addView(chordScroll, csLp);
        addView(chordHeader, chLp);

        // 24-fret neck
        HorizontalScrollView neckScroll = new HorizontalScrollView(context);
        neckScroll.setHorizontalScrollBarEnabled(true);
        neckView = new FretboardNeckView(context);
        neckScroll.addView(neckView);
        LayoutParams neckLp = new LayoutParams(LayoutParams.MATCH_PARENT, MacOSTheme.dpInt(context, 150));
        neckLp.topMargin = MacOSTheme.dpInt(context, 8);
        addView(neckScroll, neckLp);

        applyLocalizedTexts();
        rebuildDurationBar();
        rebuildChordStrip();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        store.addListener(this);
        AppI18n.getInstance().addListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        store.removeListener(this);
        AppI18n.getInstance().removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onDocumentChanged(int songVersion, int revision) {
        post(() -> {
            rebuildDurationBar();
            neckView.invalidate();
        });
    }

    @Override
    public void onCaretChanged(int measureNumber, int beatIndex, int stringNumber, int voiceIndex, int activeTrackNumber) {
        post(() -> {
            rebuildDurationBar();
            neckView.invalidate();
        });
    }

    @Override
    public void onLanguageChanged(String language) {
        post(() -> {
            applyLocalizedTexts();
            rebuildDurationBar();
        });
    }

    private void applyLocalizedTexts() {
        chordModeControl.setOptions(Arrays.asList(
                new MacSegmentedControlView.SegmentOption("strum", AppI18n.t("fret.modeStrum")),
                new MacSegmentedControlView.SegmentOption("diagram", AppI18n.t("fret.modeDiagram"))
        ));
        chordModeControl.setSelectedId(chordMode);
    }

    private void rebuildDurationBar() {
        durationBar.removeAllViews();
        Context ctx = getContext();
        TGVoice voice = store.getCurrentVoice();
        int currentDur = voice != null ? voice.getDuration().getValue() : TGDuration.QUARTER;
        int gap = MacOSTheme.dpInt(ctx, 4);

        for (int i = 0; i < DURATION_VALUES.length; i++) {
            final int durVal = DURATION_VALUES[i];
            MacSystemButton btn = new MacSystemButton(ctx);
            btn.setCompact(true);
            btn.setLabel(DURATION_LABELS[i]);
            btn.setVariant(durVal == currentDur ? MacSystemButton.Variant.PRIMARY : MacSystemButton.Variant.SECONDARY);
            btn.setOnClickListener(v -> setBeatDuration(durVal));
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = gap;
            durationBar.addView(btn, lp);
        }

        MacSystemButton restBtn = new MacSystemButton(ctx);
        restBtn.setCompact(true);
        restBtn.setLabel(AppI18n.t("fret.rest"));
        restBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        restBtn.setOnClickListener(v -> clearCurrentBeatNotes());

        MacSystemButton delBtn = new MacSystemButton(ctx);
        delBtn.setCompact(true);
        delBtn.setLabel(AppI18n.t("fret.del"));
        delBtn.setVariant(MacSystemButton.Variant.DANGER);
        delBtn.setOnClickListener(v -> deleteCurrentStringNote());

        LayoutParams rLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        rLp.leftMargin = MacOSTheme.dpInt(ctx, 10);
        durationBar.addView(restBtn, rLp);

        LayoutParams dLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dLp.leftMargin = gap;
        durationBar.addView(delBtn, dLp);
    }

    private void rebuildChordStrip() {
        chordStrip.removeAllViews();
        Context ctx = getContext();
        int gap = MacOSTheme.dpInt(ctx, 4);
        for (int i = 0; i < QUICK_CHORDS.length; i++) {
            final String name = QUICK_CHORDS[i];
            MacSystemButton btn = new MacSystemButton(ctx);
            btn.setCompact(true);
            btn.setVariant(MacSystemButton.Variant.SECONDARY);
            btn.setLabel(name);
            btn.setOnClickListener(v -> applyQuickChord(name));
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = gap;
            chordStrip.addView(btn, lp);
        }
    }

    private void setBeatDuration(int durValue) {
        TGVoice voice = store.getCurrentVoice();
        if (voice == null) return;
        voice.getDuration().setValue(durValue);
        store.markEdited(true);
    }

    private void clearCurrentBeatNotes() {
        TGVoice voice = store.getCurrentVoice();
        if (voice == null) return;
        voice.getNotes().clear();
        store.markEdited(true);
    }

    private void deleteCurrentStringNote() {
        TGVoice voice = store.getCurrentVoice();
        if (voice == null) return;
        int str = store.getStringNumber();
        TGNote existing = findNoteOnString(voice, str);
        if (existing != null) {
            voice.removeNote(existing);
            store.markEdited(true);
        }
    }

    private void applyQuickChord(String chordName) {
        ChordsLibrary.ChordVoicing voicing = ChordsLibrary.CHORD_DICTIONARY.get(chordName);
        TGBeat beat = store.getCurrentBeat();
        TGTrack track = store.getActiveTrack();
        if (voicing == null || beat == null || track == null) return;

        TGFactory factory = store.getSongManager().getFactory();
        TGChord chord = factory.newChord(track.stringCount());
        chord.setName(voicing.name);
        chord.setFirstFret(voicing.firstFret);
        for (int s = 0; s < Math.min(track.stringCount(), voicing.strings.length); s++) {
            chord.addFretValue(s, voicing.strings[s]);
        }
        beat.setChord(chord);

        if ("strum".equals(chordMode)) {
            TGVoice voice = beat.getVoice(store.getVoiceIndex());
            if (voice != null) {
                voice.getNotes().clear();
                for (int s = 0; s < Math.min(track.stringCount(), voicing.strings.length); s++) {
                    int fret = voicing.strings[s];
                    if (fret >= 0) {
                        TGNote note = factory.newNote();
                        note.setString(s + 1);
                        note.setValue(fret);
                        note.setVelocity(TGVelocities.DEFAULT);
                        voice.addNote(note);
                    }
                }
            }
        }
        store.markEdited(true);
        if (playbackBridge != null) {
            playbackBridge.syncSongAndChannels();
            for (int s = 0; s < Math.min(track.stringCount(), voicing.strings.length); s++) {
                if (voicing.strings[s] >= 0) {
                    playbackBridge.previewNote(track, s + 1, voicing.strings[s]);
                    break;
                }
            }
        }
    }

    private void insertNoteAt(int stringNumber, int fret) {
        TGTrack track = store.getActiveTrack();
        TGVoice voice = store.getCurrentVoice();
        if (track == null || voice == null) return;
        if (stringNumber < 1 || stringNumber > track.stringCount()) return;

        TGNote existing = findNoteOnString(voice, stringNumber);
        if (existing != null) {
            if (existing.getValue() == fret) {
                voice.removeNote(existing);
            } else {
                existing.setValue(fret);
            }
        } else {
            TGNote note = store.getSongManager().getFactory().newNote();
            note.setString(stringNumber);
            note.setValue(fret);
            note.setVelocity(TGVelocities.DEFAULT);
            voice.addNote(note);
        }
        store.setCaret(store.getMeasureNumber(), store.getBeatIndex(), stringNumber, store.getVoiceIndex());
        store.markEdited(true);
        if (playbackBridge != null) {
            playbackBridge.previewNote(track, stringNumber, fret);
        }
    }

    private static TGNote findNoteOnString(TGVoice voice, int stringNumber) {
        List<TGNote> notes = voice.getNotes();
        for (int i = 0; i < notes.size(); i++) {
            TGNote n = notes.get(i);
            if (n.getString() == stringNumber) {
                return n;
            }
        }
        return null;
    }

    private final class FretboardNeckView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fretPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint notePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final int cellWidthPx;

        FretboardNeckView(Context context) {
            super(context);
            cellWidthPx = MacOSTheme.dpInt(context, 42);
            bgPaint.setColor(MacOSTheme.Colors.DEEPEST_GREY);
            fretPaint.setColor(MacOSTheme.Colors.BORDER_STRONG);
            fretPaint.setStrokeWidth(Math.max(1f, MacOSTheme.dp(context, 1.5f)));
            stringPaint.setColor(MacOSTheme.Colors.TEXT_SECONDARY);
            dotPaint.setColor(MacOSTheme.Colors.HOVER_WHITE_8);
            notePaint.setColor(MacOSTheme.Colors.SYSTEM_BLUE);
            textPaint.setColor(MacOSTheme.Colors.TEXT_ON_ACCENT);
            textPaint.setTextSize(MacOSTheme.dp(context, 11));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = cellWidthPx * (FRET_COUNT + 1);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            setMeasuredDimension(width, Math.max(height, MacOSTheme.dpInt(getContext(), 140)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            canvas.drawRect(0, 0, w, h, bgPaint);

            TGTrack track = store.getActiveTrack();
            int strings = track != null ? Math.max(1, track.stringCount()) : 6;
            float rowH = h / (strings + 1f);

            // Fret lines + fret numbers
            for (int f = 0; f <= FRET_COUNT; f++) {
                float x = (f + 1) * cellWidthPx;
                fretPaint.setStrokeWidth(f == 0 ? MacOSTheme.dp(getContext(), 3) : MacOSTheme.dp(getContext(), 1));
                canvas.drawLine(x, rowH * 0.5f, x, h - rowH * 0.5f, fretPaint);
                if (f == 3 || f == 5 || f == 7 || f == 9 || f == 12 || f == 15 || f == 17 || f == 19 || f == 21 || f == 24) {
                    canvas.drawCircle(x - cellWidthPx * 0.5f, h * 0.5f, MacOSTheme.dp(getContext(), 4), dotPaint);
                }
                textPaint.setColor(MacOSTheme.Colors.TEXT_DISABLED);
                canvas.drawText(String.valueOf(f), f * cellWidthPx + cellWidthPx * 0.5f, rowH * 0.4f, textPaint);
            }

            // Strings
            for (int s = 1; s <= strings; s++) {
                float y = s * rowH;
                stringPaint.setStrokeWidth(Math.max(1f, MacOSTheme.dp(getContext(), 0.8f + s * 0.25f)));
                canvas.drawLine(0, y, w, y, stringPaint);
            }

            // Current beat notes
            TGVoice voice = store.getCurrentVoice();
            if (voice != null) {
                textPaint.setColor(MacOSTheme.Colors.TEXT_ON_ACCENT);
                for (TGNote note : voice.getNotes()) {
                    int s = note.getString();
                    int f = note.getValue();
                    if (s >= 1 && s <= strings && f >= 0 && f <= FRET_COUNT) {
                        float cx = f * cellWidthPx + cellWidthPx * 0.5f;
                        float cy = s * rowH;
                        canvas.drawCircle(cx, cy, MacOSTheme.dp(getContext(), 10), notePaint);
                        canvas.drawText(String.valueOf(f), cx, cy + MacOSTheme.dp(getContext(), 4), textPaint);
                    }
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                TGTrack track = store.getActiveTrack();
                int strings = track != null ? Math.max(1, track.stringCount()) : 6;
                float rowH = getHeight() / (strings + 1f);
                int fret = Math.max(0, Math.min(FRET_COUNT, (int) (event.getX() / cellWidthPx)));
                int stringNum = Math.max(1, Math.min(strings, Math.round(event.getY() / rowH)));
                insertNoteAt(stringNum, fret);
                invalidate();
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
        }
    }
}
