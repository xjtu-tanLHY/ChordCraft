package com.chordcraft.android.ui.panels;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.chordcraft.android.audio.ChordCraftPlaybackBridge;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacListRowView;
import com.chordcraft.android.ui.components.MacPanelView;
import com.chordcraft.android.ui.components.MacSegmentedControlView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.Arrays;
import java.util.List;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTrack;

/**
 * Tracks & Mixer panel: Track list with Mute/Solo, Add/Clone/Remove,
 * Volume/Balance/Percussion, Tuning & Capo, and GM Instrument selector.
 */
public class TrackMixerPanelView extends ScrollView implements
        ChordCraftDocumentStore.DocumentListener,
        AppI18n.Listener {

    private static final String[] GM_INSTRUMENTS = {
            "0: Acoustic Grand Piano",
            "24: Acoustic Guitar (Nylon)",
            "25: Acoustic Guitar (Steel)",
            "26: Electric Guitar (Jazz)",
            "27: Electric Guitar (Clean)",
            "28: Electric Guitar (Muted)",
            "29: Overdriven Guitar",
            "30: Distortion Guitar",
            "33: Electric Bass (Finger)",
            "34: Electric Bass (Pick)",
            "35: Fretless Bass",
            "40: Violin",
            "48: String Ensemble 1",
            "52: Choir Aahs",
            "73: Flute"
    };

    private static final int[] GM_PROGRAMS = {
            0, 24, 25, 26, 27, 28, 29, 30, 33, 34, 35, 40, 48, 52, 73
    };

    private static final String[] NOTE_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private final ChordCraftDocumentStore store;
    private final ChordCraftPlaybackBridge playbackBridge;

    private final LinearLayout rootColumn;
    private final MacPanelView tracksCard;
    private final LinearLayout trackListContainer;
    private final MacSystemButton addBtn;
    private final MacSystemButton cloneBtn;
    private final MacSystemButton removeBtn;

    private final MacSegmentedControlView tabControl;
    private final MacPanelView detailCard;
    private final LinearLayout detailContainer;

    private String activeTab = "mixer";
    private boolean interactingWithSlider = false;

    public TrackMixerPanelView(Context context, ChordCraftDocumentStore store, ChordCraftPlaybackBridge playbackBridge) {
        this(context, null, store, playbackBridge);
    }

    public TrackMixerPanelView(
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

        // Header + track actions
        tracksCard = new MacPanelView(context);
        tracksCard.setVariant(MacPanelView.Variant.CONTENT);

        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);

        addBtn = new MacSystemButton(context);
        addBtn.setVariant(MacSystemButton.Variant.PRIMARY);
        addBtn.setCompact(true);
        addBtn.setOnClickListener(v -> addTrack());

        cloneBtn = new MacSystemButton(context);
        cloneBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        cloneBtn.setCompact(true);
        cloneBtn.setOnClickListener(v -> cloneActiveTrack());

        removeBtn = new MacSystemButton(context);
        removeBtn.setVariant(MacSystemButton.Variant.DANGER);
        removeBtn.setCompact(true);
        removeBtn.setOnClickListener(v -> removeActiveTrack());

        int gap = MacOSTheme.dpInt(context, 8);
        actionRow.addView(addBtn);
        LinearLayout.LayoutParams cloneLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cloneLp.leftMargin = gap;
        actionRow.addView(cloneBtn, cloneLp);
        LinearLayout.LayoutParams remLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        remLp.leftMargin = gap;
        actionRow.addView(removeBtn, remLp);

        tracksCard.addContentView(actionRow);

        trackListContainer = new LinearLayout(context);
        trackListContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = MacOSTheme.dpInt(context, 10);
        tracksCard.addContentView(trackListContainer);

        rootColumn.addView(tracksCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Tab selector
        tabControl = new MacSegmentedControlView(context);
        tabControl.setFullWidth(true);
        tabControl.setOnSelectListener(id -> {
            activeTab = id;
            refreshDetail();
        });
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabLp.topMargin = MacOSTheme.dpInt(context, 12);
        rootColumn.addView(tabControl, tabLp);

        // Detail card
        detailCard = new MacPanelView(context);
        detailCard.setVariant(MacPanelView.Variant.CONTENT);
        detailContainer = detailCard.getContentContainer();
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        detailLp.topMargin = MacOSTheme.dpInt(context, 12);
        rootColumn.addView(detailCard, detailLp);

        applyLocalizedTexts();
        refreshAll();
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
        post(this::refreshUnlessInteracting);
    }

    @Override
    public void onCaretChanged(int measureNumber, int beatIndex, int stringNumber, int voiceIndex, int activeTrackNumber) {
        post(this::refreshUnlessInteracting);
    }

    /**
     * Every mixer interaction calls {@code store.markEdited()}, which notifies listeners
     * synchronously. Rebuilding the detail pane while the user is dragging a SeekBar would
     * destroy the view under the finger, so the refresh is deferred until the drag ends.
     */
    private void refreshUnlessInteracting() {
        if (this.interactingWithSlider) {
            return;
        }
        refreshAll();
    }

    @Override
    public void onLanguageChanged(String language) {
        post(() -> {
            applyLocalizedTexts();
            refreshAll();
        });
    }

    private void applyLocalizedTexts() {
        tracksCard.setTitle(AppI18n.t("mixer.title"));
        addBtn.setLabel(AppI18n.t("mixer.addTrack"));
        cloneBtn.setLabel(AppI18n.t("mixer.clone"));
        removeBtn.setLabel(AppI18n.t("mixer.remove"));
        tabControl.setOptions(Arrays.asList(
                new MacSegmentedControlView.SegmentOption("mixer", AppI18n.t("mixer.tab.mixer")),
                new MacSegmentedControlView.SegmentOption("tuning", AppI18n.t("mixer.tab.tuning")),
                new MacSegmentedControlView.SegmentOption("instrument", AppI18n.t("mixer.tab.instrument"))
        ));
        tabControl.setSelectedId(activeTab);
    }

    public void refreshAll() {
        refreshTrackList();
        refreshDetail();
    }

    private void refreshTrackList() {
        trackListContainer.removeAllViews();
        TGSong song = store.getSong();
        if (song == null) return;

        int activeNum = store.getActiveTrackNumber();
        removeBtn.setEnabled(song.countTracks() > 1);

        for (int i = 0; i < song.countTracks(); i++) {
            TGTrack track = song.getTrack(i);
            MacListRowView row = new MacListRowView(getContext());
            row.setIcon(String.valueOf(track.getNumber()));
            row.setLabel(track.getName() != null ? track.getName() : ("Track " + track.getNumber()));
            row.setRowSelected(track.getNumber() == activeNum);
            row.setShowDivider(i < song.countTracks() - 1);

            LinearLayout trailing = new LinearLayout(getContext());
            trailing.setOrientation(LinearLayout.HORIZONTAL);
            trailing.setGravity(Gravity.CENTER_VERTICAL);

            MacSystemButton muteBtn = new MacSystemButton(getContext());
            muteBtn.setCompact(true);
            muteBtn.setLabel("M");
            muteBtn.setVariant(track.isMute() ? MacSystemButton.Variant.DANGER : MacSystemButton.Variant.GHOST);
            muteBtn.setOnClickListener(v -> {
                track.setMute(!track.isMute());
                store.markEdited(true);
                syncAudio();
            });

            MacSystemButton soloBtn = new MacSystemButton(getContext());
            soloBtn.setCompact(true);
            soloBtn.setLabel("S");
            soloBtn.setVariant(track.isSolo() ? MacSystemButton.Variant.PRIMARY : MacSystemButton.Variant.GHOST);
            soloBtn.setOnClickListener(v -> {
                track.setSolo(!track.isSolo());
                store.markEdited(true);
                syncAudio();
            });

            trailing.addView(muteBtn);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sLp.leftMargin = MacOSTheme.dpInt(getContext(), 4);
            trailing.addView(soloBtn, sLp);

            row.setTrailingView(trailing);
            row.setOnClickListener(v -> store.setActiveTrackNumber(track.getNumber()));
            trackListContainer.addView(row);
        }
    }

    private void refreshDetail() {
        detailContainer.removeAllViews();
        TGTrack track = store.getActiveTrack();
        if (track == null) return;
        detailCard.setTitle(track.getName());
        detailCard.setSubtitle(track.stringCount() + " " + AppI18n.t("mixer.strUnit"));

        if ("tuning".equals(activeTab)) {
            buildTuningTab(track);
        } else if ("instrument".equals(activeTab)) {
            buildInstrumentTab(track);
        } else {
            buildMixerTab(track);
        }
    }

    private void buildMixerTab(TGTrack track) {
        Context ctx = getContext();
        TGChannel ch = findChannel(track);

        // Name row
        LinearLayout nameRow = new LinearLayout(ctx);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText nameInput = new EditText(ctx);
        nameInput.setText(track.getName());
        nameInput.setHint(AppI18n.t("mixer.namePlaceholder"));
        nameInput.setSingleLine(true);
        MacOSTheme.Fonts.applySans(nameInput, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        nameInput.setHintTextColor(MacOSTheme.Colors.TEXT_DISABLED);
        nameInput.setBackground(MacOSTheme.roundedRect(
                ctx, MacOSTheme.Colors.DEEPEST_GREY, MacOSTheme.Radii.INPUT_DP,
                MacOSTheme.Colors.BORDER_DEFAULT, 1f));
        int pad = MacOSTheme.dpInt(ctx, 8);
        nameInput.setPadding(pad, pad, pad, pad);

        MacSystemButton saveNameBtn = new MacSystemButton(ctx);
        saveNameBtn.setCompact(true);
        saveNameBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        saveNameBtn.setLabel(AppI18n.t("mixer.save"));
        saveNameBtn.setOnClickListener(v -> {
            String next = nameInput.getText().toString().trim();
            if (!next.isEmpty()) {
                track.setName(next);
                store.markEdited(false);
            }
        });

        nameRow.addView(nameInput, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        saveLp.leftMargin = MacOSTheme.dpInt(ctx, 8);
        nameRow.addView(saveNameBtn, saveLp);
        detailContainer.addView(nameRow);

        if (ch != null) {
            detailContainer.addView(createSliderRow(
                    AppI18n.t("mixer.volume"),
                    ch.getVolume(),
                    127,
                    val -> {
                        ch.setVolume((short) val);
                        store.markEdited(true);
                        syncAudio();
                    }
            ));
            detailContainer.addView(createSliderRow(
                    AppI18n.t("mixer.balance"),
                    ch.getBalance(),
                    127,
                    val -> {
                        ch.setBalance((short) val);
                        store.markEdited(true);
                        syncAudio();
                    }
            ));

            LinearLayout percRow = new LinearLayout(ctx);
            percRow.setOrientation(LinearLayout.HORIZONTAL);
            percRow.setGravity(Gravity.CENTER_VERTICAL);
            percRow.setPadding(0, MacOSTheme.dpInt(ctx, 10), 0, 0);

            TextView percLabel = new TextView(ctx);
            percLabel.setText(AppI18n.t("mixer.percussion") + " (" + AppI18n.t("mixer.bank128") + ")");
            MacOSTheme.Fonts.applySans(percLabel, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
            percRow.addView(percLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Switch percSwitch = new Switch(ctx);
            percSwitch.setChecked(ch.isPercussionChannel());
            percSwitch.setOnCheckedChangeListener((btn, checked) -> {
                ch.setBank(checked ? TGChannel.DEFAULT_PERCUSSION_BANK : TGChannel.DEFAULT_BANK);
                store.markEdited(true);
                syncAudio();
            });
            percRow.addView(percSwitch);
            detailContainer.addView(percRow);
        }
    }

    private void buildTuningTab(TGTrack track) {
        Context ctx = getContext();

        // Capo control
        LinearLayout capoRow = new LinearLayout(ctx);
        capoRow.setOrientation(LinearLayout.HORIZONTAL);
        capoRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView capoLabel = new TextView(ctx);
        capoLabel.setText(AppI18n.t("mixer.capo") + ": " + track.getOffset());
        MacOSTheme.Fonts.applySans(capoLabel, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        capoRow.addView(capoLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        MacSystemButton capoMinus = new MacSystemButton(ctx);
        capoMinus.setCompact(true);
        capoMinus.setVariant(MacSystemButton.Variant.SECONDARY);
        capoMinus.setLabel("-");
        capoMinus.setOnClickListener(v -> {
            if (track.getOffset() > 0) {
                track.setOffset(track.getOffset() - 1);
                store.markEdited(true);
                syncAudio();
            }
        });

        MacSystemButton capoPlus = new MacSystemButton(ctx);
        capoPlus.setCompact(true);
        capoPlus.setVariant(MacSystemButton.Variant.SECONDARY);
        capoPlus.setLabel("+");
        capoPlus.setOnClickListener(v -> {
            if (track.getOffset() < 12) {
                track.setOffset(track.getOffset() + 1);
                store.markEdited(true);
                syncAudio();
            }
        });

        capoRow.addView(capoMinus);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pLp.leftMargin = MacOSTheme.dpInt(ctx, 6);
        capoRow.addView(capoPlus, pLp);
        detailContainer.addView(capoRow);

        // Per-string tuning rows
        List<TGString> strings = track.getStrings();
        for (int i = 0; i < strings.size(); i++) {
            TGString s = strings.get(i);
            MacListRowView row = new MacListRowView(ctx);
            row.setIcon(String.valueOf(s.getNumber()));
            row.setLabel(formatPitch(s.getValue()));
            row.setDetailMono(true);
            row.setDetail("MIDI " + s.getValue());
            row.setShowDivider(i < strings.size() - 1);

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.HORIZONTAL);

            MacSystemButton down = new MacSystemButton(ctx);
            down.setCompact(true);
            down.setVariant(MacSystemButton.Variant.GHOST);
            down.setLabel("-1");
            down.setOnClickListener(v -> {
                s.setValue(Math.max(12, s.getValue() - 1));
                store.markEdited(true);
                syncAudio();
            });

            MacSystemButton up = new MacSystemButton(ctx);
            up.setCompact(true);
            up.setVariant(MacSystemButton.Variant.GHOST);
            up.setLabel("+1");
            up.setOnClickListener(v -> {
                s.setValue(Math.min(108, s.getValue() + 1));
                store.markEdited(true);
                syncAudio();
            });

            btns.addView(down);
            btns.addView(up);
            row.setTrailingView(btns);
            detailContainer.addView(row);
        }
    }

    private void buildInstrumentTab(TGTrack track) {
        Context ctx = getContext();
        TGChannel ch = findChannel(track);
        int currentProg = ch != null ? ch.getProgram() : 25;

        for (int i = 0; i < GM_INSTRUMENTS.length; i++) {
            int prog = GM_PROGRAMS[i];
            MacListRowView row = new MacListRowView(ctx);
            row.setLabel(GM_INSTRUMENTS[i]);
            row.setRowSelected(prog == currentProg);
            row.setShowDivider(i < GM_INSTRUMENTS.length - 1);
            row.setOnClickListener(v -> {
                if (ch != null) {
                    ch.setProgram((short) prog);
                    store.markEdited(true);
                    syncAudio();
                }
            });
            detailContainer.addView(row);
        }
    }

    private interface IntConsumer {
        void accept(int value);
    }

    private LinearLayout createSliderRow(String title, int current, int max, IntConsumer onChanged) {
        Context ctx = getContext();
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, MacOSTheme.dpInt(ctx, 10), 0, 0);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        MacOSTheme.Fonts.applySans(titleView, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        TextView valView = new TextView(ctx);
        valView.setText(String.valueOf(current));
        MacOSTheme.Fonts.applyMono(valView, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        header.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(valView);

        SeekBar seekBar = new SeekBar(ctx);
        seekBar.setMax(max);
        seekBar.setProgress(Math.max(0, Math.min(max, current)));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                valView.setText(String.valueOf(progress));
                if (fromUser) {
                    onChanged.accept(progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {
                interactingWithSlider = true;
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                interactingWithSlider = false;
                // Re-sync once the drag finished (changes were suppressed while dragging).
                post(TrackMixerPanelView.this::refreshAll);
            }
        });

        col.addView(header);
        col.addView(seekBar);
        return col;
    }

    private TGChannel findChannel(TGTrack track) {
        TGSong song = store.getSong();
        if (song == null || track == null) return null;
        return store.getSongManager().getChannel(song, track.getChannelId());
    }

    private void addTrack() {
        TGSong song = store.getSong();
        if (song == null) return;
        TGSongManager sm = store.getSongManager();
        TGTrack newTrack = sm.addTrack(song);
        newTrack.setName("Track " + newTrack.getNumber());
        store.setActiveTrackNumber(newTrack.getNumber());
        store.markEdited(true);
        syncAudio();
    }

    private void cloneActiveTrack() {
        TGSong song = store.getSong();
        TGTrack active = store.getActiveTrack();
        if (song == null || active == null) return;
        TGTrack cloned = store.getSongManager().cloneTrack(song, active);
        if (cloned != null) {
            cloned.setName((active.getName() != null ? active.getName() : "Track") + " (Copy)");
            store.setActiveTrackNumber(cloned.getNumber());
            store.markEdited(true);
            syncAudio();
        }
    }

    private void removeActiveTrack() {
        TGSong song = store.getSong();
        TGTrack active = store.getActiveTrack();
        if (song == null || active == null || song.countTracks() <= 1) return;
        store.getSongManager().removeTrack(song, active);
        store.setActiveTrackNumber(1);
        store.markEdited(true);
        syncAudio();
    }

    private void syncAudio() {
        if (playbackBridge != null) {
            playbackBridge.syncSongAndChannels();
        }
    }

    private static String formatPitch(int midi) {
        int note = ((midi % 12) + 12) % 12;
        int octave = (midi / 12) - 1;
        return NOTE_NAMES[note] + octave;
    }
}
