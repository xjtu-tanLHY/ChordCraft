package com.chordcraft.android.ui.panels;

import android.content.Context;
import android.text.InputType;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.chordcraft.android.api.LlmClientService;
import com.chordcraft.android.api.LocalApiServer;
import com.chordcraft.android.audio.ChordCraftPlaybackBridge;
import com.chordcraft.android.canvas.ScoreCanvasView;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacPanelView;
import com.chordcraft.android.ui.components.MacSegmentedControlView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.Arrays;

import app.tuxguitar.graphics.control.TGLayout;

/**
 * Settings panel: Live EN/zh-CN language switcher, OpenAI-compatible LLM config + Test Connection,
 * Local HTTP & MCP Server toggle (127.0.0.1:18866), Audio/Metronome, Score Layout flags, and Reset/New.
 */
public class SettingsPanelView extends ScrollView implements AppI18n.Listener {

    private final ChordCraftDocumentStore store;
    private final LlmClientService llmService;
    private final LocalApiServer localApiServer;
    private final ChordCraftPlaybackBridge playbackBridge;
    private final ScoreCanvasView scoreCanvas;

    private final LinearLayout rootColumn;
    private volatile String testResultMsg = "";

    public SettingsPanelView(
            Context context,
            ChordCraftDocumentStore store,
            LlmClientService llmService,
            LocalApiServer localApiServer,
            ChordCraftPlaybackBridge playbackBridge,
            ScoreCanvasView scoreCanvas
    ) {
        this(context, null, store, llmService, localApiServer, playbackBridge, scoreCanvas);
    }

    public SettingsPanelView(
            Context context,
            AttributeSet attrs,
            ChordCraftDocumentStore store,
            LlmClientService llmService,
            LocalApiServer localApiServer,
            ChordCraftPlaybackBridge playbackBridge,
            ScoreCanvasView scoreCanvas
    ) {
        super(context, attrs);
        this.store = store;
        this.llmService = llmService;
        this.localApiServer = localApiServer;
        this.playbackBridge = playbackBridge;
        this.scoreCanvas = scoreCanvas;
        setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);

        int pad = MacOSTheme.dpInt(context, MacOSTheme.Spacing.LG_DP);
        rootColumn = new LinearLayout(context);
        rootColumn.setOrientation(LinearLayout.VERTICAL);
        rootColumn.setPadding(pad, pad, pad, pad);
        addView(rootColumn, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        rebuildAll();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        AppI18n.getInstance().addListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        AppI18n.getInstance().removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onLanguageChanged(String language) {
        post(this::rebuildAll);
    }

    public void rebuildAll() {
        rootColumn.removeAllViews();
        Context ctx = getContext();

        // Title & subtitle
        TextView title = new TextView(ctx);
        title.setText(AppI18n.t("settings.title"));
        MacOSTheme.Fonts.applySerif(title, MacOSTheme.Fonts.HEADING_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        rootColumn.addView(title);

        TextView subtitle = new TextView(ctx);
        subtitle.setText(AppI18n.t("settings.subtitle"));
        MacOSTheme.Fonts.applySans(subtitle, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = MacOSTheme.dpInt(ctx, 4);
        subLp.bottomMargin = MacOSTheme.dpInt(ctx, 14);
        rootColumn.addView(subtitle, subLp);

        buildLanguageCard();
        buildLlmCard();
        buildMcpCard();
        buildAudioLayoutCard();
    }

    private void buildLanguageCard() {
        MacPanelView card = new MacPanelView(getContext());
        card.setVariant(MacPanelView.Variant.CONTENT);
        card.setTitle(AppI18n.t("settings.langTitle"));

        TextView desc = new TextView(getContext());
        desc.setText(AppI18n.t("settings.langDesc"));
        MacOSTheme.Fonts.applySans(desc, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        card.addContentView(desc);

        MacSegmentedControlView langSeg = new MacSegmentedControlView(getContext());
        langSeg.setFullWidth(true);
        langSeg.setOptions(Arrays.asList(
                new MacSegmentedControlView.SegmentOption(AppI18n.LANG_EN, "English"),
                new MacSegmentedControlView.SegmentOption(AppI18n.LANG_ZH_CN, "\u7B80\u4F53\u4E2D\u6587")
        ));
        langSeg.setSelectedId(AppI18n.getInstance().getLanguage());
        langSeg.setOnSelectListener(id -> AppI18n.getInstance().setLanguage(id));

        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = MacOSTheme.dpInt(getContext(), 8);
        card.addContentView(langSeg);
        langSeg.setLayoutParams(sLp);

        addCard(card);
    }

    private void buildLlmCard() {
        Context ctx = getContext();
        MacPanelView card = new MacPanelView(ctx);
        card.setVariant(MacPanelView.Variant.CONTENT);
        card.setTitle(AppI18n.t("settings.llmTitle"));
        card.setSubtitle(AppI18n.t("settings.llmCompat"));

        // Preset buttons
        LinearLayout presetsRow = new LinearLayout(ctx);
        presetsRow.setOrientation(LinearLayout.HORIZONTAL);
        LlmClientService.LlmConfig cfg = llmService.getConfig();
        for (int i = 0; i < LlmClientService.LLM_PROVIDER_PRESETS.size(); i++) {
            LlmClientService.LlmProviderPreset p = LlmClientService.LLM_PROVIDER_PRESETS.get(i);
            MacSystemButton btn = new MacSystemButton(ctx);
            btn.setCompact(true);
            btn.setLabel(p.label);
            btn.setVariant(p.id.equals(cfg.presetId)
                    ? MacSystemButton.Variant.PRIMARY
                    : MacSystemButton.Variant.SECONDARY);
            btn.setOnClickListener(v -> {
                llmService.applyPreset(p.id, true);
                llmService.saveConfig();
                rebuildAll();
            });
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) bLp.leftMargin = MacOSTheme.dpInt(ctx, 6);
            presetsRow.addView(btn, bLp);
        }
        card.addContentView(presetsRow);

        EditText baseUrlInput = addField(card, AppI18n.t("settings.baseUrl"), cfg.baseUrl, "", false);
        EditText apiKeyInput = addField(card, AppI18n.t("settings.apiKey"), cfg.apiKey,
                AppI18n.t("settings.apiKeyPlaceholder"), true);
        EditText modelInput = addField(card, AppI18n.t("settings.model"), cfg.model, "", false);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = MacOSTheme.dpInt(ctx, 10);

        MacSystemButton saveBtn = new MacSystemButton(ctx);
        saveBtn.setCompact(true);
        saveBtn.setVariant(MacSystemButton.Variant.PRIMARY);
        saveBtn.setLabel(AppI18n.t("settings.save"));
        saveBtn.setOnClickListener(v -> {
            LlmClientService.LlmConfig next = llmService.getConfig();
            next.baseUrl = baseUrlInput.getText().toString().trim();
            next.apiKey = apiKeyInput.getText().toString().trim();
            next.model = modelInput.getText().toString().trim();
            llmService.setConfig(next);
            llmService.saveConfig();
            testResultMsg = AppI18n.t("settings.savedBadge");
            rebuildAll();
        });

        MacSystemButton testBtn = new MacSystemButton(ctx);
        testBtn.setCompact(true);
        testBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        testBtn.setLabel(AppI18n.t("settings.testConn"));
        testBtn.setOnClickListener(v -> {
            testResultMsg = AppI18n.t("settings.testing");
            rebuildAll();
            new Thread(() -> {
                LlmClientService.ConnectionTestResult res = llmService.testConnection();
                testResultMsg = res.message;
                post(this::rebuildAll);
            }, "ChordCraft-LlmTest").start();
        });

        btnRow.addView(saveBtn);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tLp.leftMargin = MacOSTheme.dpInt(ctx, 8);
        btnRow.addView(testBtn, tLp);

        if (!testResultMsg.isEmpty()) {
            TextView msgView = new TextView(ctx);
            msgView.setText(testResultMsg);
            MacOSTheme.Fonts.applyMono(msgView, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mLp.leftMargin = MacOSTheme.dpInt(ctx, 10);
            btnRow.addView(msgView, mLp);
        }

        card.addContentView(btnRow);
        btnRow.setLayoutParams(brLp);
        addCard(card);
    }

    private void buildMcpCard() {
        Context ctx = getContext();
        MacPanelView card = new MacPanelView(ctx);
        card.setVariant(MacPanelView.Variant.CONTENT);
        card.setTitle(AppI18n.t("settings.mcpTitle"));

        LocalApiServer.LocalServerStatus st = localApiServer.getStatus();
        card.setSubtitle(st.running
                ? (AppI18n.t("settings.listening") + " · " + st.requestCount + " req")
                : AppI18n.t("settings.stopped"));

        LocalApiServer.LocalServerConfig srvCfg = localApiServer.getConfig();
        EditText portInput = addField(card, AppI18n.t("settings.port"), String.valueOf(srvCfg.port), "18866", false);
        EditText tokenInput = addField(card, AppI18n.t("settings.bearer"), srvCfg.bearerToken,
                AppI18n.t("settings.bearerPlaceholder"), true);

        MacSystemButton toggleBtn = new MacSystemButton(ctx);
        toggleBtn.setCompact(true);
        toggleBtn.setVariant(st.running ? MacSystemButton.Variant.DANGER : MacSystemButton.Variant.PRIMARY);
        toggleBtn.setLabel(st.running ? AppI18n.t("settings.stopped") : AppI18n.t("settings.listening"));
        toggleBtn.setOnClickListener(v -> {
            if (localApiServer.isRunning()) {
                localApiServer.stop();
            } else {
                LocalApiServer.LocalServerConfig next = localApiServer.getConfig();
                try {
                    next.port = Integer.parseInt(portInput.getText().toString().trim());
                } catch (NumberFormatException ignored) {
                    next.port = LocalApiServer.DEFAULT_PORT;
                }
                next.bearerToken = tokenInput.getText().toString().trim();
                localApiServer.start(next);
            }
            rebuildAll();
        });

        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = MacOSTheme.dpInt(ctx, 10);
        card.addContentView(toggleBtn);
        toggleBtn.setLayoutParams(tbLp);

        TextView endpoints = new TextView(ctx);
        endpoints.setText("http://" + srvCfg.host + ":" + srvCfg.port + "/mcp\n"
                + "http://" + srvCfg.host + ":" + srvCfg.port + "/api/v1/tools");
        MacOSTheme.Fonts.applyMono(endpoints, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        epLp.topMargin = MacOSTheme.dpInt(ctx, 8);
        card.addContentView(endpoints);
        endpoints.setLayoutParams(epLp);

        addCard(card);
    }

    private void buildAudioLayoutCard() {
        Context ctx = getContext();
        MacPanelView card = new MacPanelView(ctx);
        card.setVariant(MacPanelView.Variant.CONTENT);
        card.setTitle(AppI18n.t("settings.audioTitle"));
        card.setSubtitle(AppI18n.t("settings.sf2Ready"));

        // Metronome switch
        LinearLayout metRow = new LinearLayout(ctx);
        metRow.setOrientation(LinearLayout.HORIZONTAL);
        metRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView metLabel = new TextView(ctx);
        metLabel.setText(AppI18n.t("settings.metronome"));
        MacOSTheme.Fonts.applySans(metLabel, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        Switch metSwitch = new Switch(ctx);
        metSwitch.setChecked(playbackBridge != null && playbackBridge.isMetronomeEnabled());
        metSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (playbackBridge != null) playbackBridge.setMetronomeEnabled(checked);
        });
        metRow.addView(metLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        metRow.addView(metSwitch);
        card.addContentView(metRow);

        // Layout mode
        if (scoreCanvas != null) {
            MacSegmentedControlView layoutSeg = new MacSegmentedControlView(ctx);
            layoutSeg.setFullWidth(true);
            layoutSeg.setOptions(Arrays.asList(
                    new MacSegmentedControlView.SegmentOption("v", AppI18n.t("settings.layoutVertical")),
                    new MacSegmentedControlView.SegmentOption("h", AppI18n.t("settings.layoutHorizontal"))
            ));
            layoutSeg.setSelectedId(scoreCanvas.getLayoutMode() == TGLayout.MODE_HORIZONTAL ? "h" : "v");
            layoutSeg.setOnSelectListener(id -> scoreCanvas.setLayoutMode(
                    "h".equals(id) ? TGLayout.MODE_HORIZONTAL : TGLayout.MODE_VERTICAL));
            LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lsLp.topMargin = MacOSTheme.dpInt(ctx, 10);
            card.addContentView(layoutSeg);
            layoutSeg.setLayoutParams(lsLp);

            // Display layer flags
            int flags = scoreCanvas.getLayoutStyleFlags();
            addFlagRow(card, AppI18n.t("settings.flag.score"), (flags & TGLayout.DISPLAY_SCORE) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_SCORE));
            addFlagRow(card, AppI18n.t("settings.flag.tab"), (flags & TGLayout.DISPLAY_TABLATURE) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_TABLATURE));
            addFlagRow(card, AppI18n.t("settings.flag.multitrack"), (flags & TGLayout.DISPLAY_MULTITRACK) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_MULTITRACK));
            addFlagRow(card, AppI18n.t("settings.flag.compact"), (flags & TGLayout.DISPLAY_COMPACT) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_COMPACT));
            addFlagRow(card, AppI18n.t("settings.flag.chordName"), (flags & TGLayout.DISPLAY_CHORD_NAME) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_CHORD_NAME));
            addFlagRow(card, AppI18n.t("settings.flag.chordDiagram"), (flags & TGLayout.DISPLAY_CHORD_DIAGRAM) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.DISPLAY_CHORD_DIAGRAM));
            addFlagRow(card, AppI18n.t("settings.flag.playhead"), (flags & TGLayout.HIGHLIGHT_PLAYED_BEAT) != 0,
                    () -> scoreCanvas.toggleLayoutFlag(TGLayout.HIGHLIGHT_PLAYED_BEAT));
        }

        // Reset demo / New empty
        LinearLayout songBtns = new LinearLayout(ctx);
        songBtns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = MacOSTheme.dpInt(ctx, 12);

        MacSystemButton resetBtn = new MacSystemButton(ctx);
        resetBtn.setCompact(true);
        resetBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        resetBtn.setLabel(AppI18n.t("settings.resetDemo"));
        resetBtn.setOnClickListener(v -> store.loadDemoSong());

        MacSystemButton newBtn = new MacSystemButton(ctx);
        newBtn.setCompact(true);
        newBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        newBtn.setLabel(AppI18n.t("settings.newEmpty"));
        newBtn.setOnClickListener(v -> store.newEmptySong("Untitled"));

        songBtns.addView(resetBtn);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nLp.leftMargin = MacOSTheme.dpInt(ctx, 8);
        songBtns.addView(newBtn, nLp);
        card.addContentView(songBtns);
        songBtns.setLayoutParams(sbLp);

        addCard(card);
    }

    private void addFlagRow(MacPanelView card, String label, boolean checked, Runnable onToggle) {
        Context ctx = getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, MacOSTheme.dpInt(ctx, 6), 0, 0);

        TextView tv = new TextView(ctx);
        tv.setText(label);
        MacOSTheme.Fonts.applySans(tv, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        Switch sw = new Switch(ctx);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, c) -> onToggle.run());

        row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sw);
        card.addContentView(row);
    }

    private EditText addField(MacPanelView card, String label, String value, String hint, boolean password) {
        Context ctx = getContext();
        TextView tv = new TextView(ctx);
        tv.setText(label);
        MacOSTheme.Fonts.applySans(tv, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_SECONDARY);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = MacOSTheme.dpInt(ctx, 8);
        card.addContentView(tv);
        tv.setLayoutParams(tLp);

        EditText et = new EditText(ctx);
        et.setSingleLine(true);
        et.setText(value != null ? value : "");
        et.setHint(hint != null ? hint : "");
        if (password) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        MacOSTheme.Fonts.applyMono(et, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        et.setHintTextColor(MacOSTheme.Colors.TEXT_DISABLED);
        et.setBackground(MacOSTheme.roundedRect(
                ctx, MacOSTheme.Colors.DEEPEST_GREY, MacOSTheme.Radii.INPUT_DP,
                MacOSTheme.Colors.BORDER_DEFAULT, 1f));
        int pad = MacOSTheme.dpInt(ctx, 8);
        et.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = MacOSTheme.dpInt(ctx, 4);
        card.addContentView(et);
        et.setLayoutParams(eLp);
        return et;
    }

    private void addCard(MacPanelView card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = MacOSTheme.dpInt(getContext(), 12);
        rootColumn.addView(card, lp);
    }
}
