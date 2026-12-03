package com.chordcraft.android.ui.panels;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.chordcraft.android.audio.ChordCraftPlaybackBridge;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacPanelView;
import com.chordcraft.android.ui.components.MacSegmentedControlView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.Arrays;
import java.util.List;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGColor;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMarker;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTimeSignature;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;
import app.tuxguitar.song.models.effects.TGEffectTremoloBar;
import app.tuxguitar.song.models.effects.TGEffectTremoloPicking;
import app.tuxguitar.song.models.effects.TGEffectTrill;

/**
 * Inspector panel for TuxGuitar note/beat articulations and measure header controls
 * (Tempo, Time Sig, Key Sig, Clef, Repeats, Marker, Transpose).
 */
public class EffectsPalettePanelView extends ScrollView implements
        ChordCraftDocumentStore.DocumentListener,
        AppI18n.Listener {

    private final ChordCraftDocumentStore store;
    private final ChordCraftPlaybackBridge playbackBridge;

    private final LinearLayout rootColumn;
    private final MacSegmentedControlView tabControl;
    private final MacPanelView contentCard;
    private final LinearLayout contentContainer;

    private String activeTab = "effects";
    private boolean applyToEnd = true;
    private boolean transposeAllTracks = false;

    public EffectsPalettePanelView(Context context, ChordCraftDocumentStore store, ChordCraftPlaybackBridge playbackBridge) {
        this(context, null, store, playbackBridge);
    }

    public EffectsPalettePanelView(
            Context context,
            AttributeSet attrs,
            ChordCraftDocumentStore store,
            ChordCraftPlaybackBridge playbackBridge
    ) {
        super(context, attrs);
        this.store = store;
        this.playbackBridge = playbackBridge;
        setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);

        int pad = MacOSTheme.dpInt(context, MacOSTheme.Spacing.LG_DP);
        rootColumn = new LinearLayout(context);
        rootColumn.setOrientation(LinearLayout.VERTICAL);
        rootColumn.setPadding(pad, pad, pad, pad);
        addView(rootColumn, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        tabControl = new MacSegmentedControlView(context);
        tabControl.setFullWidth(true);
        tabControl.setOnSelectListener(id -> {
            activeTab = id;
            refreshContent();
        });
        rootColumn.addView(tabControl, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        contentCard = new MacPanelView(context);
        contentCard.setVariant(MacPanelView.Variant.CONTENT);
        contentContainer = contentCard.getContentContainer();
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = MacOSTheme.dpInt(context, 12);
        rootColumn.addView(contentCard, cardLp);

        applyLocalizedTexts();
        refreshContent();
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
        post(this::refreshContent);
    }

    @Override
    public void onCaretChanged(int measureNumber, int beatIndex, int stringNumber, int voiceIndex, int activeTrackNumber) {
        post(this::refreshContent);
    }

    @Override
    public void onLanguageChanged(String language) {
        post(() -> {
            applyLocalizedTexts();
            refreshContent();
        });
    }

    private void applyLocalizedTexts() {
        tabControl.setOptions(Arrays.asList(
                new MacSegmentedControlView.SegmentOption("effects", AppI18n.t("fx.tab.effects")),
                new MacSegmentedControlView.SegmentOption("measure", AppI18n.t("fx.tab.measure"))
        ));
        tabControl.setSelectedId(activeTab);
    }

    public void refreshContent() {
        contentContainer.removeAllViews();
        contentCard.setTitle(AppI18n.t("fx.title"));

        if ("measure".equals(activeTab)) {
            buildMeasureTab();
        } else {
            buildEffectsTab();
        }
    }

    private void buildEffectsTab() {
        TGNote note = findCurrentNote();
        TGBeat beat = store.getCurrentBeat();
        if (note == null) {
            contentCard.setSubtitle(AppI18n.t("fx.noNote"));
        } else {
            contentCard.setSubtitle(AppI18n.t("fx.fretLabel") + " " + note.getValue()
                    + " · " + AppI18n.t("status.stringPrefix") + " " + note.getString());
        }

        // Boolean articulations
        addSectionHeader(AppI18n.t("fx.articulations"));
        TGNoteEffect eff = note != null ? note.getEffect() : null;

        addToggleGrid(new String[]{
                AppI18n.t("fx.bool.vibrato"), AppI18n.t("fx.bool.hammer"),
                AppI18n.t("fx.bool.slide"), AppI18n.t("fx.bool.palmMute"),
                AppI18n.t("fx.bool.ghost"), AppI18n.t("fx.bool.dead"),
                AppI18n.t("fx.bool.letRing"), AppI18n.t("fx.bool.staccato"),
                AppI18n.t("fx.bool.accent"), AppI18n.t("fx.bool.heavyAccent"),
                AppI18n.t("fx.bool.tapping"), AppI18n.t("fx.bool.slapping"),
                AppI18n.t("fx.bool.popping"), AppI18n.t("fx.bool.fadeIn")
        }, new boolean[]{
                eff != null && eff.isVibrato(), eff != null && eff.isHammer(),
                eff != null && eff.isSlide(), eff != null && eff.isPalmMute(),
                eff != null && eff.isGhostNote(), eff != null && eff.isDeadNote(),
                eff != null && eff.isLetRing(), eff != null && eff.isStaccato(),
                eff != null && eff.isAccentuatedNote(), eff != null && eff.isHeavyAccentuatedNote(),
                eff != null && eff.isTapping(), eff != null && eff.isSlapping(),
                eff != null && eff.isPopping(), eff != null && eff.isFadeIn()
        }, index -> toggleBooleanEffect(index));

        // Harmonic / Bend / Trill / Tremolo
        addSectionHeader(AppI18n.t("fx.harmonic") + " / " + AppI18n.t("fx.bend"));
        LinearLayout advRow = createChipRow();
        addChip(advRow, AppI18n.t("fx.harmonic"), eff != null && eff.isHarmonic(), () -> toggleHarmonic());
        addChip(advRow, AppI18n.t("fx.bend"), eff != null && eff.isBend(), () -> toggleBend());
        addChip(advRow, AppI18n.t("fx.trill1"), eff != null && eff.isTrill(), () -> toggleTrill());
        addChip(advRow, AppI18n.t("fx.trem16"), eff != null && eff.isTremoloPicking(), () -> toggleTremoloPicking());
        addChip(advRow, AppI18n.t("fx.diveBar"), eff != null && eff.isTremoloBar(), () -> toggleDiveBar());
        contentContainer.addView(advRow);

        // Pick Stroke
        addSectionHeader(AppI18n.t("fx.pickStroke"));
        LinearLayout strokeRow = createChipRow();
        int dir = beat != null ? beat.getStroke().getDirection() : TGStroke.STROKE_NONE;
        addChip(strokeRow, AppI18n.t("fx.none"), dir == TGStroke.STROKE_NONE, () -> setStroke(TGStroke.STROKE_NONE));
        addChip(strokeRow, AppI18n.t("fx.down"), dir == TGStroke.STROKE_DOWN, () -> setStroke(TGStroke.STROKE_DOWN));
        addChip(strokeRow, AppI18n.t("fx.up"), dir == TGStroke.STROKE_UP, () -> setStroke(TGStroke.STROKE_UP));
        contentContainer.addView(strokeRow);
    }

    private void buildMeasureTab() {
        TGMeasure measure = store.getCurrentMeasure();
        TGSong song = store.getSong();
        if (measure == null || song == null) return;
        TGMeasureHeader header = measure.getHeader();
        contentCard.setSubtitle(AppI18n.t("fx.measureOf") + " " + header.getNumber()
                + " " + AppI18n.t("fx.of") + " " + song.countMeasureHeaders());

        // Apply scope toggle
        MacSystemButton scopeBtn = new MacSystemButton(getContext());
        scopeBtn.setCompact(true);
        scopeBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        scopeBtn.setLabel(applyToEnd ? AppI18n.t("fx.applyToEnd") : AppI18n.t("fx.applyMeasureOnly"));
        scopeBtn.setOnClickListener(v -> {
            applyToEnd = !applyToEnd;
            refreshContent();
        });
        contentContainer.addView(scopeBtn);

        // Tempo
        addSectionHeader(AppI18n.t("fx.tempo") + ": " + header.getTempo().getQuarterValue() + " BPM");
        LinearLayout tempoRow = createChipRow();
        for (int delta : new int[]{-10, -2, +2, +10}) {
            addChip(tempoRow, (delta > 0 ? "+" : "") + delta, false, () -> {
                int next = Math.max(30, Math.min(300, header.getTempo().getQuarterValue() + delta));
                changeTempo(header, next);
            });
        }
        contentContainer.addView(tempoRow);

        // Time signature
        TGTimeSignature ts = header.getTimeSignature();
        addSectionHeader(AppI18n.t("fx.timeSig") + ": " + ts.getNumerator() + "/" + ts.getDenominator().getValue());
        LinearLayout tsRow = createChipRow();
        int[][] sigs = {{4, 4}, {3, 4}, {6, 8}, {5, 4}, {7, 8}};
        for (int[] sig : sigs) {
            boolean active = ts.getNumerator() == sig[0] && ts.getDenominator().getValue() == sig[1];
            addChip(tsRow, sig[0] + "/" + sig[1], active, () -> changeTimeSignature(header, sig[0], sig[1]));
        }
        contentContainer.addView(tsRow);

        // Key signature
        addSectionHeader(AppI18n.t("fx.keySig") + ": " + measure.getKeySignature());
        LinearLayout keyRow = createChipRow();
        addChip(keyRow, "-1", false, () -> changeKeySignature(measure, Math.max(-7, measure.getKeySignature() - 1)));
        addChip(keyRow, "C (0)", measure.getKeySignature() == 0, () -> changeKeySignature(measure, 0));
        addChip(keyRow, "+1", false, () -> changeKeySignature(measure, Math.min(7, measure.getKeySignature() + 1)));
        contentContainer.addView(keyRow);

        // Clef
        addSectionHeader(AppI18n.t("fx.clef"));
        LinearLayout clefRow = createChipRow();
        addChip(clefRow, AppI18n.t("fx.clef.treble"), measure.getClef() == TGMeasure.CLEF_TREBLE,
                () -> changeClef(measure, TGMeasure.CLEF_TREBLE));
        addChip(clefRow, AppI18n.t("fx.clef.bass"), measure.getClef() == TGMeasure.CLEF_BASS,
                () -> changeClef(measure, TGMeasure.CLEF_BASS));
        addChip(clefRow, AppI18n.t("fx.clef.tenor"), measure.getClef() == TGMeasure.CLEF_TENOR,
                () -> changeClef(measure, TGMeasure.CLEF_TENOR));
        addChip(clefRow, AppI18n.t("fx.clef.alto"), measure.getClef() == TGMeasure.CLEF_ALTO,
                () -> changeClef(measure, TGMeasure.CLEF_ALTO));
        contentContainer.addView(clefRow);

        // Repeats
        addSectionHeader(AppI18n.t("fx.repeats"));
        LinearLayout repRow = createChipRow();
        addChip(repRow, AppI18n.t("fx.repeatOpen"), header.isRepeatOpen(), () -> {
            header.setRepeatOpen(!header.isRepeatOpen());
            store.markEdited(true);
        });
        addChip(repRow, AppI18n.t("fx.repeatClose"), header.getRepeatClose() > 0, () -> {
            header.setRepeatClose(header.getRepeatClose() > 0 ? 0 : 1);
            store.markEdited(true);
        });
        contentContainer.addView(repRow);

        // Marker
        addSectionHeader(AppI18n.t("fx.marker"));
        LinearLayout markerRow = new LinearLayout(getContext());
        markerRow.setOrientation(LinearLayout.HORIZONTAL);
        markerRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText markerInput = new EditText(getContext());
        markerInput.setSingleLine(true);
        markerInput.setHint(AppI18n.t("fx.markerPlaceholder"));
        if (header.hasMarker()) {
            markerInput.setText(header.getMarker().getTitle());
        }
        MacOSTheme.Fonts.applySans(markerInput, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        markerInput.setHintTextColor(MacOSTheme.Colors.TEXT_DISABLED);
        markerInput.setBackground(MacOSTheme.roundedRect(
                getContext(), MacOSTheme.Colors.DEEPEST_GREY, MacOSTheme.Radii.INPUT_DP,
                MacOSTheme.Colors.BORDER_DEFAULT, 1f));
        int pad = MacOSTheme.dpInt(getContext(), 8);
        markerInput.setPadding(pad, pad, pad, pad);

        MacSystemButton setMarkerBtn = new MacSystemButton(getContext());
        setMarkerBtn.setCompact(true);
        setMarkerBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        setMarkerBtn.setLabel(AppI18n.t("fx.set"));
        setMarkerBtn.setOnClickListener(v -> {
            String title = markerInput.getText().toString().trim();
            if (title.isEmpty()) {
                header.setMarker(null);
            } else {
                TGMarker marker = store.getSongManager().getFactory().newMarker();
                marker.setMeasure(header.getNumber());
                marker.setTitle(title);
                TGColor c = store.getSongManager().getFactory().newColor();
                c.setR(255);
                c.setG(159);
                c.setB(10);
                marker.setColor(c);
                header.setMarker(marker);
            }
            store.markEdited(false);
        });
        markerRow.addView(markerInput, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        smLp.leftMargin = MacOSTheme.dpInt(getContext(), 8);
        markerRow.addView(setMarkerBtn, smLp);
        contentContainer.addView(markerRow);

        // Transpose
        addSectionHeader(AppI18n.t("fx.transpose"));
        LinearLayout trRow = createChipRow();
        addChip(trRow, transposeAllTracks ? AppI18n.t("fx.scopeAll") : AppI18n.t("fx.scopeTrack"),
                transposeAllTracks, () -> {
                    transposeAllTracks = !transposeAllTracks;
                    refreshContent();
                });
        addChip(trRow, "-1", false, () -> transposeNotes(-1));
        addChip(trRow, "+1", false, () -> transposeNotes(+1));
        addChip(trRow, "-12", false, () -> transposeNotes(-12));
        addChip(trRow, "+12", false, () -> transposeNotes(+12));
        contentContainer.addView(trRow);
    }

    private void toggleBooleanEffect(int index) {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        switch (index) {
            case 0: eff.setVibrato(!eff.isVibrato()); break;
            case 1: eff.setHammer(!eff.isHammer()); break;
            case 2: eff.setSlide(!eff.isSlide()); break;
            case 3: eff.setPalmMute(!eff.isPalmMute()); break;
            case 4: eff.setGhostNote(!eff.isGhostNote()); break;
            case 5: eff.setDeadNote(!eff.isDeadNote()); break;
            case 6: eff.setLetRing(!eff.isLetRing()); break;
            case 7: eff.setStaccato(!eff.isStaccato()); break;
            case 8: eff.setAccentuatedNote(!eff.isAccentuatedNote()); break;
            case 9: eff.setHeavyAccentuatedNote(!eff.isHeavyAccentuatedNote()); break;
            case 10: eff.setTapping(!eff.isTapping()); break;
            case 11: eff.setSlapping(!eff.isSlapping()); break;
            case 12: eff.setPopping(!eff.isPopping()); break;
            case 13: eff.setFadeIn(!eff.isFadeIn()); break;
            default: break;
        }
        store.markEdited(true);
    }

    private void toggleHarmonic() {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        if (eff.isHarmonic()) {
            eff.setHarmonic(null);
        } else {
            TGEffectHarmonic h = store.getSongManager().getFactory().newEffectHarmonic();
            h.setType(TGEffectHarmonic.TYPE_NATURAL);
            eff.setHarmonic(h);
        }
        store.markEdited(true);
    }

    private void toggleBend() {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        if (eff.isBend()) {
            eff.setBend(null);
        } else {
            TGEffectBend bend = store.getSongManager().getFactory().newEffectBend();
            bend.addPoint(0, 0);
            bend.addPoint(6, TGEffectBend.SEMITONE_LENGTH * 2);
            bend.addPoint(12, TGEffectBend.SEMITONE_LENGTH * 2);
            eff.setBend(bend);
        }
        store.markEdited(true);
    }

    private void toggleTrill() {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        if (eff.isTrill()) {
            eff.setTrill(null);
        } else {
            TGFactory f = store.getSongManager().getFactory();
            TGEffectTrill trill = f.newEffectTrill();
            trill.setFret(note.getValue() + 1);
            trill.getDuration().setValue(TGDuration.SIXTEENTH);
            eff.setTrill(trill);
        }
        store.markEdited(true);
    }

    private void toggleTremoloPicking() {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        if (eff.isTremoloPicking()) {
            eff.setTremoloPicking(null);
        } else {
            TGEffectTremoloPicking tp = store.getSongManager().getFactory().newEffectTremoloPicking();
            tp.getDuration().setValue(TGDuration.SIXTEENTH);
            eff.setTremoloPicking(tp);
        }
        store.markEdited(true);
    }

    private void toggleDiveBar() {
        TGNote note = findCurrentNote();
        if (note == null) return;
        TGNoteEffect eff = note.getEffect();
        if (eff.isTremoloBar()) {
            eff.setTremoloBar(null);
        } else {
            TGEffectTremoloBar bar = store.getSongManager().getFactory().newEffectTremoloBar();
            bar.addPoint(0, 0);
            bar.addPoint(6, -TGEffectTremoloBar.MAX_VALUE_LENGTH / 2);
            bar.addPoint(12, 0);
            eff.setTremoloBar(bar);
        }
        store.markEdited(true);
    }

    private void setStroke(int direction) {
        TGBeat beat = store.getCurrentBeat();
        if (beat == null) return;
        beat.getStroke().setDirection(direction);
        beat.getStroke().setValue(direction == TGStroke.STROKE_NONE ? 0 : TGDuration.SIXTEENTH);
        store.markEdited(true);
    }

    private void changeTempo(TGMeasureHeader header, int bpm) {
        TGSong song = store.getSong();
        if (song == null) return;
        if (applyToEnd) {
            for (int i = header.getNumber() - 1; i < song.countMeasureHeaders(); i++) {
                song.getMeasureHeader(i).getTempo().setQuarterValue(bpm);
            }
        } else {
            header.getTempo().setQuarterValue(bpm);
        }
        store.markEdited(true);
        if (playbackBridge != null) playbackBridge.syncSongAndChannels();
    }

    private void changeTimeSignature(TGMeasureHeader header, int num, int denom) {
        TGSong song = store.getSong();
        if (song == null) return;
        TGFactory factory = store.getSongManager().getFactory();
        TGTimeSignature ts = factory.newTimeSignature();
        ts.setNumerator(num);
        ts.getDenominator().setValue(denom);
        store.getSongManager().changeTimeSignature(song, header, ts, applyToEnd);
        store.markEdited(true);
        if (playbackBridge != null) playbackBridge.syncSongAndChannels();
    }

    private void changeKeySignature(TGMeasure measure, int keySig) {
        TGSong song = store.getSong();
        TGTrack track = store.getActiveTrack();
        if (song == null || track == null) return;
        store.getSongManager().getTrackManager().changeKeySignature(track, measure, keySig, applyToEnd);
        store.markEdited(true);
    }

    private void changeClef(TGMeasure measure, int clef) {
        TGTrack track = store.getActiveTrack();
        if (track == null) return;
        store.getSongManager().getTrackManager().changeClef(track, measure, clef, applyToEnd);
        store.markEdited(true);
    }

    private void transposeNotes(int semitones) {
        TGSong song = store.getSong();
        if (song == null) return;
        TGSongManager sm = store.getSongManager();
        if (transposeAllTracks) {
            for (int t = 0; t < song.countTracks(); t++) {
                sm.getTrackManager().transposeNotes(song.getTrack(t), semitones, true, true, -1);
            }
        } else {
            TGTrack active = store.getActiveTrack();
            if (active != null) {
                sm.getTrackManager().transposeNotes(active, semitones, true, true, -1);
            }
        }
        store.markEdited(true);
        if (playbackBridge != null) playbackBridge.syncSongAndChannels();
    }

    private TGNote findCurrentNote() {
        var voice = store.getCurrentVoice();
        if (voice == null) return null;
        int str = store.getStringNumber();
        List<TGNote> notes = voice.getNotes();
        for (int i = 0; i < notes.size(); i++) {
            TGNote n = notes.get(i);
            if (n.getString() == str) {
                return n;
            }
        }
        return notes.isEmpty() ? null : notes.get(0);
    }

    private void addSectionHeader(String title) {
        TextView tv = new TextView(getContext());
        tv.setText(title);
        MacOSTheme.Fonts.applySans(tv, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_SECONDARY);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = MacOSTheme.dpInt(getContext(), 10);
        lp.bottomMargin = MacOSTheme.dpInt(getContext(), 4);
        contentContainer.addView(tv, lp);
    }

    private LinearLayout createChipRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private void addChip(LinearLayout parent, String label, boolean active, Runnable action) {
        MacSystemButton btn = new MacSystemButton(getContext());
        btn.setCompact(true);
        btn.setLabel(label);
        btn.setVariant(active ? MacSystemButton.Variant.PRIMARY : MacSystemButton.Variant.SECONDARY);
        btn.setOnClickListener(v -> action.run());
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        if (parent.getChildCount() > 0) {
            lp.leftMargin = MacOSTheme.dpInt(getContext(), 6);
        }
        parent.addView(btn, lp);
    }

    private interface IntAction {
        void run(int index);
    }

    private void addToggleGrid(String[] labels, boolean[] states, IntAction onToggle) {
        int cols = 2;
        for (int i = 0; i < labels.length; i += cols) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = MacOSTheme.dpInt(getContext(), 6);

            for (int c = 0; c < cols && (i + c) < labels.length; c++) {
                final int idx = i + c;
                MacSystemButton btn = new MacSystemButton(getContext());
                btn.setCompact(true);
                btn.setLabel(labels[idx]);
                btn.setVariant(states[idx] ? MacSystemButton.Variant.PRIMARY : MacSystemButton.Variant.SECONDARY);
                btn.setOnClickListener(v -> onToggle.run(idx));
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c > 0) bLp.leftMargin = MacOSTheme.dpInt(getContext(), 6);
                row.addView(btn, bLp);
            }
            contentContainer.addView(row, rowLp);
        }
    }
}
