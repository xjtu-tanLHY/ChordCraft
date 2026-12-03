package com.chordcraft.android;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.chordcraft.android.api.AsciiTabRenderer;
import com.chordcraft.android.api.LlmClientService;
import com.chordcraft.android.api.LocalApiServer;
import com.chordcraft.android.api.ScoreCompositionTools;
import com.chordcraft.android.audio.ChordCraftPlaybackBridge;
import com.chordcraft.android.canvas.ScoreCanvasView;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.core.ChordCraftFileService;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacSegmentedControlView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.components.VibrancySidebarView;
import com.chordcraft.android.ui.components.VibrancyToolbarView;
import com.chordcraft.android.ui.panels.EffectsPalettePanelView;
import com.chordcraft.android.ui.panels.FretboardChordPanelView;
import com.chordcraft.android.ui.panels.LlmAssistantPanelView;
import com.chordcraft.android.ui.panels.SettingsPanelView;
import com.chordcraft.android.ui.panels.TrackMixerPanelView;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * ChordCraft Android main shell in macOS Frosted Glass Dark styling.
 * Responsive layout: >=900dp fixed 240dp sidebar + workspace + toggleable 360dp AI drawer;
 * <900dp overlay drawers. Includes 52dp toolbar, ScoreCanvasView, collapsible bottom tray,
 * SAF Open/Save/Export, and 28dp status bar.
 */
public class MainActivity extends AppCompatActivity implements
        ChordCraftDocumentStore.DocumentListener,
        ChordCraftPlaybackBridge.PlaybackStateListener,
        AppI18n.Listener {

    private static final int REQ_OPEN_DOCUMENT = 4101;
    private static final int REQ_CREATE_DOCUMENT = 4102;
    private static final String LLM_PREFS_NAME = "chordcraft_llm_config";
    private static final String[] EXPORT_FORMATS = {"tg", "gp5", "gp4", "gp3", "mid", "txt", "ly", "musicxml"};

    private ChordCraftDocumentStore store;
    private ChordCraftFileService fileService;
    private ChordCraftPlaybackBridge playbackBridge;
    private ScoreCompositionTools compositionTools;
    private LlmClientService llmService;
    private LocalApiServer localApiServer;

    private VibrancyToolbarView toolbarView;
    private VibrancySidebarView sidebarView;
    private FrameLayout sidebarOverlayScrim;
    private FrameLayout workspaceHost;
    private LinearLayout editorWorkspace;
    private ScoreCanvasView scoreCanvas;

    private LinearLayout trayContainer;
    private MacSegmentedControlView trayTabs;
    private MacSystemButton trayCollapseBtn;
    private FrameLayout trayBody;
    private FretboardChordPanelView fretboardPanel;
    private EffectsPalettePanelView trayEffectsPanel;
    private ScrollView asciiScroll;
    private TextView asciiTextView;

    private TrackMixerPanelView mixerPanel;
    private EffectsPalettePanelView effectsPanel;
    private SettingsPanelView settingsPanel;

    private FrameLayout aiDrawerContainer;
    private LlmAssistantPanelView llmPanel;

    private TextView statusLeftView;
    private TextView statusRightView;

    private MacSystemButton navToggleBtn;
    private MacSystemButton playBtn;
    private MacSystemButton stopBtn;
    private MacSystemButton undoBtn;
    private MacSystemButton redoBtn;
    private MacSystemButton fileBtn;
    private MacSystemButton aiBtn;

    private String activeNavId = "editor";
    private String activeTrayTab = "fretboard";
    private boolean trayExpanded = true;
    private boolean aiDrawerOpen = false;
    private boolean mobileSidebarOpen = false;
    private String pendingExportFormat = "tg";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            AppI18n.getInstance().init(this);

            initServices();
            buildRootUi();

            store.addListener(this);
            playbackBridge.addPlaybackStateListener(this);
            AppI18n.getInstance().addListener(this);

            syncSongToViews();
            applyLocalizedTexts();
            updateToolbarAndStatus();
        } catch (Throwable t) {
            Log.e("ChordCraft", "Startup error", t);
            showStartupErrorScreen(t);
        }
    }

    private void showStartupErrorScreen(Throwable t) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);
        TextView tv = new TextView(this);
        int pad = MacOSTheme.dpInt(this, 16);
        tv.setPadding(pad, pad, pad, pad);
        tv.setTextColor(MacOSTheme.Colors.SYSTEM_RED);
        tv.setTextSize(13f);
        tv.setText("ChordCraft startup error:\n\n" + Log.getStackTraceString(t));
        tv.setTextIsSelectable(true);
        sv.addView(tv);
        setContentView(sv);
        applySystemBarInsets(sv);
    }

    private void initServices() {
        store = ChordCraftDocumentStore.getInstance();
        fileService = new ChordCraftFileService(store);
        playbackBridge = new ChordCraftPlaybackBridge(this, store.getTgContext());
        playbackBridge.setSong(store.getSong());

        compositionTools = new ScoreCompositionTools(new ScoreCompositionTools.SongStateAdapter() {
            @Override
            public TGSong getSong() {
                return store.getSong();
            }

            @Override
            public void setSong(TGSong song) {
                runOnUiThread(() -> store.setSong(song, store.getCurrentFileName()));
            }

            @Override
            public void beginBatch(String label) {
                // Undoable edits tracked per action/song snapshot
            }

            @Override
            public void endBatch() {
                // No-op
            }

            @Override
            public void notifySongChanged() {
                runOnUiThread(() -> {
                    store.markEdited(true);
                    playbackBridge.syncSongAndChannels();
                });
            }

            @Override
            public ScoreCompositionTools.PlaybackController getPlaybackController() {
                return new ScoreCompositionTools.PlaybackController() {
                    @Override public void play() { runOnUiThread(() -> playbackBridge.play()); }
                    @Override public void pause() { runOnUiThread(() -> playbackBridge.pause()); }
                    @Override public void stop() { runOnUiThread(() -> playbackBridge.stop()); }
                    @Override public void seekToMeasure(int m) { runOnUiThread(() -> playbackBridge.seekToMeasure(m)); }
                    @Override public void setSpeedMultiplier(double m) { playbackBridge.setSpeedMultiplier((float) m); }
                    @Override public void setMetronomeEnabled(boolean e) { playbackBridge.setMetronomeEnabled(e); }
                    @Override public void setLoopRange(int s, int e) { playbackBridge.setLoopRange(s, e); }
                    @Override public void clearLoopRange() { playbackBridge.clearLoopRange(); }
                    @Override
                    public ScoreCompositionTools.PlaybackStatusSnapshot getStatus() {
                        return new ScoreCompositionTools.PlaybackStatusSnapshot(
                                playbackBridge.isPlaying() ? "playing" : "stopped",
                                playbackBridge.getCurrentMeasureNumber(),
                                playbackBridge.getCurrentBeatIndex(),
                                playbackBridge.getSpeedMultiplier(),
                                playbackBridge.isMetronomeEnabled(),
                                -1,
                                -1
                        );
                    }
                };
            }
        }, store.getSongManager());

        llmService = new LlmClientService(compositionTools);
        llmService.setPersistenceHook(new LlmClientService.ConfigPersistenceHook() {
            @Override
            public LlmClientService.LlmConfig load() {
                SharedPreferences sp = getSharedPreferences(LLM_PREFS_NAME, Context.MODE_PRIVATE);
                LlmClientService.LlmConfig cfg = new LlmClientService.LlmConfig();
                cfg.presetId = sp.getString("presetId", cfg.presetId);
                cfg.baseUrl = sp.getString("baseUrl", cfg.baseUrl);
                cfg.apiKey = sp.getString("apiKey", "");
                cfg.model = sp.getString("model", cfg.model);
                return cfg;
            }

            @Override
            public void save(LlmClientService.LlmConfig cfg) {
                getSharedPreferences(LLM_PREFS_NAME, Context.MODE_PRIVATE).edit()
                        .putString("presetId", cfg.presetId)
                        .putString("baseUrl", cfg.baseUrl)
                        .putString("apiKey", cfg.apiKey)
                        .putString("model", cfg.model)
                        .apply();
            }
        });
        llmService.loadPersistedConfig();

        localApiServer = new LocalApiServer(compositionTools);
        localApiServer.setCallbacks(new LocalApiServer.LocalServerCallbacks() {
            @Override
            public void onStatusChange(LocalApiServer.LocalServerStatus status) {
                runOnUiThread(() -> updateToolbarAndStatus());
            }
        });
    }

    private void buildRootUi() {
        boolean wide = isWideLayout();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);

        // 52dp top toolbar
        toolbarView = new VibrancyToolbarView(this);
        toolbarView.setShowTrafficLights(wide);
        toolbarView.setCompactMode(!wide);
        buildToolbarButtons(wide);
        root.addView(toolbarView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                MacOSTheme.dpInt(this, MacOSTheme.Spacing.TOOLBAR_HEIGHT_DP)
        ));

        // Main body: FrameLayout to support both wide docked and <900dp overlay drawers
        FrameLayout bodyFrame = new FrameLayout(this);
        LinearLayout wideRow = new LinearLayout(this);
        wideRow.setOrientation(LinearLayout.HORIZONTAL);
        bodyFrame.addView(wideRow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Sidebar
        sidebarView = new VibrancySidebarView(this);
        sidebarView.setOnSelectListener(id -> {
            if (id.startsWith("track:")) {
                try {
                    int num = Integer.parseInt(id.substring(6));
                    store.setActiveTrackNumber(num);
                } catch (NumberFormatException ignored) {
                }
            } else {
                activeNavId = id;
                switchWorkspace(id);
            }
            if (!isWideLayout()) {
                mobileSidebarOpen = false;
                updateDrawerVisibility();
            }
        });

        // Workspace host
        workspaceHost = new FrameLayout(this);
        workspaceHost.setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);

        buildEditorWorkspace();
        mixerPanel = new TrackMixerPanelView(this, store, playbackBridge);
        effectsPanel = new EffectsPalettePanelView(this, store, playbackBridge);

        // AI Drawer
        aiDrawerContainer = new FrameLayout(this);
        aiDrawerContainer.setBackgroundColor(MacOSTheme.Colors.VIBRANCY_BG);
        llmPanel = new LlmAssistantPanelView(this, store, llmService, () -> {
            activeNavId = "settings";
            switchWorkspace("settings");
        });
        aiDrawerContainer.addView(llmPanel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        settingsPanel = new SettingsPanelView(this, store, llmService, localApiServer, playbackBridge, scoreCanvas);

        if (wide) {
            wideRow.addView(sidebarView, new LinearLayout.LayoutParams(
                    MacOSTheme.dpInt(this, MacOSTheme.Spacing.SIDEBAR_WIDTH_DP),
                    LinearLayout.LayoutParams.MATCH_PARENT));
            wideRow.addView(workspaceHost, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            wideRow.addView(aiDrawerContainer, new LinearLayout.LayoutParams(
                    MacOSTheme.dpInt(this, 360),
                    LinearLayout.LayoutParams.MATCH_PARENT));
        } else {
            wideRow.addView(workspaceHost, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

            sidebarOverlayScrim = new FrameLayout(this);
            sidebarOverlayScrim.setBackgroundColor(0x88000000);
            sidebarOverlayScrim.setOnClickListener(v -> {
                mobileSidebarOpen = false;
                updateDrawerVisibility();
            });
            FrameLayout.LayoutParams sbLp = new FrameLayout.LayoutParams(
                    MacOSTheme.dpInt(this, MacOSTheme.Spacing.SIDEBAR_WIDTH_DP),
                    FrameLayout.LayoutParams.MATCH_PARENT);
            sbLp.gravity = Gravity.START;
            sidebarOverlayScrim.addView(sidebarView, sbLp);
            bodyFrame.addView(sidebarOverlayScrim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            FrameLayout.LayoutParams aiLp = new FrameLayout.LayoutParams(
                    MacOSTheme.dpInt(this, 340), FrameLayout.LayoutParams.MATCH_PARENT);
            aiLp.gravity = Gravity.END;
            bodyFrame.addView(aiDrawerContainer, aiLp);
        }

        root.addView(bodyFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // 28dp Status bar
        root.addView(buildStatusBar(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                MacOSTheme.dpInt(this, 28)
        ));

        setContentView(root);
        applySystemBarInsets(root);
        switchWorkspace(activeNavId);
        updateDrawerVisibility();
    }

    /**
     * Android 15 (targetSdk 35) forces edge-to-edge: the window is laid out behind the status
     * and navigation bars, so the 52dp toolbar would slide underneath the clock/battery icons.
     * We keep drawing edge-to-edge (translucent bars, macOS look) and inset the root ourselves.
     */
    private void applySystemBarInsets(View root) {
        if (root == null) {
            return;
        }
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();
        final int toolbarHeight = MacOSTheme.dpInt(this, MacOSTheme.Spacing.TOOLBAR_HEIGHT_DP);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());

            // The toolbar grows by the status bar height and gets top padding, so its vibrancy
            // background bleeds into the status bar area instead of leaving a bare strip.
            if (toolbarView != null) {
                ViewGroup.LayoutParams lp = toolbarView.getLayoutParams();
                if (lp != null) {
                    int targetHeight = toolbarHeight + bars.top;
                    if (lp.height != targetHeight) {
                        lp.height = targetHeight;
                        toolbarView.setLayoutParams(lp);
                    }
                }
                if (toolbarView.getPaddingTop() != bars.top) {
                    toolbarView.setPadding(0, bars.top, 0, 0);
                }
            }

            // Keyboard wins over the navigation bar while it is visible, otherwise the
            // AI / settings text fields would sit behind it on gesture-nav devices.
            int bottom = Math.max(bars.bottom, ime.bottom);
            view.setPadding(baseLeft + bars.left, baseTop, baseRight + bars.right, baseBottom + bottom);
            return windowInsets;
        });

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), root);
        if (controller != null) {
            // The shell background is #1c1c1e, so system icons must be the light variant.
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        ViewCompat.requestApplyInsets(root);
    }

    private void buildToolbarButtons(boolean wide) {
        if (!wide) {
            navToggleBtn = new MacSystemButton(this);
            navToggleBtn.setCompact(true);
            navToggleBtn.setVariant(MacSystemButton.Variant.GHOST);
            navToggleBtn.setLabel("\u2630");
            navToggleBtn.setOnClickListener(v -> {
                mobileSidebarOpen = !mobileSidebarOpen;
                updateDrawerVisibility();
            });
            toolbarView.addRightView(navToggleBtn);
        }

        playBtn = new MacSystemButton(this);
        playBtn.setCompact(true);
        playBtn.setVariant(MacSystemButton.Variant.PRIMARY);
        playBtn.setOnClickListener(v -> playbackBridge.togglePlayPause());
        toolbarView.addRightView(playBtn);

        stopBtn = new MacSystemButton(this);
        stopBtn.setCompact(true);
        stopBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        stopBtn.setLabel("\u25A0");
        stopBtn.setOnClickListener(v -> playbackBridge.stop());
        toolbarView.addRightView(stopBtn);

        undoBtn = new MacSystemButton(this);
        undoBtn.setCompact(true);
        undoBtn.setVariant(MacSystemButton.Variant.GHOST);
        undoBtn.setOnClickListener(v -> performUndo());
        toolbarView.addRightView(undoBtn);

        redoBtn = new MacSystemButton(this);
        redoBtn.setCompact(true);
        redoBtn.setVariant(MacSystemButton.Variant.GHOST);
        redoBtn.setOnClickListener(v -> performRedo());
        toolbarView.addRightView(redoBtn);

        fileBtn = new MacSystemButton(this);
        fileBtn.setCompact(true);
        fileBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        fileBtn.setOnClickListener(v -> showFileDialog());
        toolbarView.addRightView(fileBtn);

        aiBtn = new MacSystemButton(this);
        aiBtn.setCompact(true);
        aiBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        aiBtn.setOnClickListener(v -> {
            aiDrawerOpen = !aiDrawerOpen;
            updateDrawerVisibility();
            updateToolbarAndStatus();
        });
        toolbarView.addRightView(aiBtn);
    }

    private void buildEditorWorkspace() {
        editorWorkspace = new LinearLayout(this);
        editorWorkspace.setOrientation(LinearLayout.VERTICAL);

        scoreCanvas = new ScoreCanvasView(this);
        scoreCanvas.setOnScoreTapListener((trackNum, measureNum, beatStart, stringNum, isLongPress) -> {
            TGTrack track = store.getSongManager().getTrack(store.getSong(), trackNum);
            int beatIdx = 0;
            if (track != null && measureNum >= 1 && measureNum <= track.countMeasures()) {
                TGMeasure m = track.getMeasure(measureNum - 1);
                for (int i = 0; i < m.countBeats(); i++) {
                    TGBeat b = m.getBeat(i);
                    if (b.getStart() == beatStart) {
                        beatIdx = i;
                        break;
                    }
                }
            }
            store.setActiveTrackNumber(trackNum);
            store.setCaret(measureNum, beatIdx, stringNum, store.getVoiceIndex());
        });
        editorWorkspace.addView(scoreCanvas, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Collapsible bottom tray
        trayContainer = new LinearLayout(this);
        trayContainer.setOrientation(LinearLayout.VERTICAL);
        trayContainer.setBackgroundColor(MacOSTheme.Colors.MID_GREY);

        View topDivider = new View(this);
        topDivider.setBackgroundColor(MacOSTheme.Colors.BORDER_DEFAULT);
        trayContainer.addView(topDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        LinearLayout trayHeader = new LinearLayout(this);
        trayHeader.setOrientation(LinearLayout.HORIZONTAL);
        trayHeader.setGravity(Gravity.CENTER_VERTICAL);
        int hPad = MacOSTheme.dpInt(this, 10);
        trayHeader.setPadding(hPad, MacOSTheme.dpInt(this, 6), hPad, MacOSTheme.dpInt(this, 6));

        trayTabs = new MacSegmentedControlView(this);
        trayTabs.setOnSelectListener(id -> {
            activeTrayTab = id;
            trayExpanded = true;
            refreshTrayBody();
        });
        trayHeader.addView(trayTabs, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        trayCollapseBtn = new MacSystemButton(this);
        trayCollapseBtn.setCompact(true);
        trayCollapseBtn.setVariant(MacSystemButton.Variant.GHOST);
        trayCollapseBtn.setOnClickListener(v -> {
            trayExpanded = !trayExpanded;
            refreshTrayBody();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cLp.leftMargin = MacOSTheme.dpInt(this, 8);
        trayHeader.addView(trayCollapseBtn, cLp);
        trayContainer.addView(trayHeader);

        trayBody = new FrameLayout(this);
        fretboardPanel = new FretboardChordPanelView(this, store, playbackBridge);
        trayEffectsPanel = new EffectsPalettePanelView(this, store, playbackBridge);

        asciiScroll = new ScrollView(this);
        asciiTextView = new TextView(this);
        int aPad = MacOSTheme.dpInt(this, 10);
        asciiTextView.setPadding(aPad, aPad, aPad, aPad);
        MacOSTheme.Fonts.applyMono(asciiTextView, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        asciiScroll.addView(asciiTextView);

        trayContainer.addView(trayBody, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, MacOSTheme.dpInt(this, 240)));
        editorWorkspace.addView(trayContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout buildStatusBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(MacOSTheme.Colors.TOOLBAR_BG);
        int padH = MacOSTheme.dpInt(this, 12);
        bar.setPadding(padH, 0, padH, 0);

        statusLeftView = new TextView(this);
        MacOSTheme.Fonts.applyMono(statusLeftView, MacOSTheme.Fonts.CAPTION_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        bar.addView(statusLeftView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        statusRightView = new TextView(this);
        MacOSTheme.Fonts.applyMono(statusRightView, MacOSTheme.Fonts.CAPTION_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        bar.addView(statusRightView);
        return bar;
    }

    private void switchWorkspace(String navId) {
        // "AI Composer" is not a workspace pane: it docks/un-docks the assistant drawer while the
        // current pane (editor / mixer / effects / settings) stays visible.
        if ("ai".equals(navId)) {
            aiDrawerOpen = true;
            updateDrawerVisibility();
            updateToolbarAndStatus();
            sidebarView.setSelectedId("ai");
            return;
        }
        workspaceHost.removeAllViews();
        View target;
        if ("mixer".equals(navId)) {
            target = mixerPanel;
        } else if ("effects".equals(navId)) {
            target = effectsPanel;
        } else if ("settings".equals(navId)) {
            target = settingsPanel;
        } else {
            target = editorWorkspace;
        }
        workspaceHost.addView(target, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        sidebarView.setSelectedId(navId);
    }

    private void performUndo() {
        if (playbackBridge.isPlaying()) {
            playbackBridge.stop();
        }
        if (store.undo()) {
            updateToolbarAndStatus();
        }
    }

    private void performRedo() {
        if (playbackBridge.isPlaying()) {
            playbackBridge.stop();
        }
        if (store.redo()) {
            updateToolbarAndStatus();
        }
    }

    private void refreshTrayBody() {
        trayBody.setVisibility(trayExpanded ? View.VISIBLE : View.GONE);
        trayCollapseBtn.setLabel(trayExpanded ? AppI18n.t("tray.collapse") : AppI18n.t("tray.expand"));
        if (!trayExpanded) return;

        trayBody.removeAllViews();
        if ("effects".equals(activeTrayTab)) {
            trayBody.addView(trayEffectsPanel, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else if ("ascii".equals(activeTrayTab)) {
            asciiTextView.setText(AsciiTabRenderer.renderAsciiTab(
                    store.getSong(), store.getActiveTrackNumber(), 1, 8));
            trayBody.addView(asciiScroll, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else {
            trayBody.addView(fretboardPanel, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
    }

    private void updateDrawerVisibility() {
        aiDrawerContainer.setVisibility(aiDrawerOpen ? View.VISIBLE : View.GONE);
        if (sidebarOverlayScrim != null) {
            sidebarOverlayScrim.setVisibility(mobileSidebarOpen ? View.VISIBLE : View.GONE);
        }
    }

    private void rebuildSidebarItems() {
        List<VibrancySidebarView.NavItem> navItems = new ArrayList<>();
        String ws = AppI18n.t("nav.section.workspace");
        String intel = AppI18n.t("nav.section.intelligence");
        String sys = AppI18n.t("nav.section.system");

        navItems.add(new VibrancySidebarView.NavItem("editor", AppI18n.t("nav.editor"), "\u266B", null, ws));
        navItems.add(new VibrancySidebarView.NavItem("mixer", AppI18n.t("nav.mixer"), "\u2630", null, ws));
        navItems.add(new VibrancySidebarView.NavItem("effects", AppI18n.t("nav.effects"), "\u2726", null, ws));
        navItems.add(new VibrancySidebarView.NavItem("ai", AppI18n.t("nav.ai"), "\u2728", null, intel));
        navItems.add(new VibrancySidebarView.NavItem("settings", AppI18n.t("nav.settings"), "\u2699", null, sys));

        TGSong song = store.getSong();
        if (song != null) {
            String tracksSec = AppI18n.t("nav.tracks");
            for (int i = 0; i < song.countTracks(); i++) {
                TGTrack t = song.getTrack(i);
                navItems.add(new VibrancySidebarView.NavItem(
                        "track:" + t.getNumber(),
                        t.getName() != null ? t.getName() : ("Track " + t.getNumber()),
                        String.valueOf(t.getNumber()),
                        t.isMute() ? "M" : (t.isSolo() ? "S" : null),
                        tracksSec
                ));
            }
        }
        sidebarView.setSectionTitle(AppI18n.t("app.brand"));
        sidebarView.setItems(navItems);
        sidebarView.setSelectedId(activeNavId);
    }

    private void applyLocalizedTexts() {
        rebuildSidebarItems();
        undoBtn.setLabel(AppI18n.t("toolbar.undo"));
        redoBtn.setLabel(AppI18n.t("toolbar.redo"));
        fileBtn.setLabel(AppI18n.t("toolbar.file"));
        trayTabs.setOptions(Arrays.asList(
                new MacSegmentedControlView.SegmentOption("fretboard", AppI18n.t("tray.fretboard")),
                new MacSegmentedControlView.SegmentOption("effects", AppI18n.t("tray.effects")),
                new MacSegmentedControlView.SegmentOption("ascii", AppI18n.t("tray.ascii"))
        ));
        trayTabs.setSelectedId(activeTrayTab);
        scoreCanvas.setLanguage(AppI18n.getInstance().getLanguage());
        refreshTrayBody();
        updateToolbarAndStatus();
    }

    private void updateToolbarAndStatus() {
        TGSong song = store.getSong();
        String title = (song != null && song.getName() != null && !song.getName().isEmpty())
                ? song.getName() : AppI18n.t("toolbar.untitled");
        toolbarView.setTitle(title);
        toolbarView.setSubtitle(store.isDirty() ? AppI18n.t("status.modified") : AppI18n.t("status.saved"));

        boolean playing = playbackBridge.isPlaying();
        playBtn.setLabel(playing ? AppI18n.t("toolbar.pause") : AppI18n.t("toolbar.play"));
        undoBtn.setEnabled(store.canUndo());
        redoBtn.setEnabled(store.canRedo());
        aiBtn.setLabel(aiDrawerOpen ? AppI18n.t("toolbar.aiOn") : AppI18n.t("toolbar.ai"));
        aiBtn.setVariant(aiDrawerOpen ? MacSystemButton.Variant.PRIMARY : MacSystemButton.Variant.SECONDARY);

        String mcpState = localApiServer.isRunning()
                ? (AppI18n.t("status.mcp") + ":" + localApiServer.getBoundPort())
                : (AppI18n.t("status.mcp") + ":Off");
        statusLeftView.setText(AppI18n.t("status.sf2Ready") + "  ·  " + mcpState
                + "  ·  " + (store.isDirty() ? AppI18n.t("status.modified") : AppI18n.t("status.saved")));

        statusRightView.setText(
                AppI18n.t("status.measurePrefix") + store.getMeasureNumber() + " "
                + AppI18n.t("status.beatPrefix") + (store.getBeatIndex() + 1) + " "
                + AppI18n.t("status.stringPrefix") + store.getStringNumber() + "  ·  "
                + AppI18n.t("status.trackPrefix") + " " + store.getActiveTrackNumber()
        );
    }

    private void syncSongToViews() {
        TGSong song = store.getSong();
        scoreCanvas.setSong(store.getSongManager(), song);
        playbackBridge.setSong(song);
        rebuildSidebarItems();
    }

    private void showFileDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(AppI18n.t("file.title"));
        String[] options = new String[EXPORT_FORMATS.length + 1];
        options[0] = AppI18n.t("file.openPicker");
        for (int i = 0; i < EXPORT_FORMATS.length; i++) {
            options[i + 1] = AppI18n.t("file.savePicker") + " (." + EXPORT_FORMATS[i] + ")";
        }
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_OPEN_DOCUMENT);
            } else {
                pendingExportFormat = EXPORT_FORMATS[which - 1];
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_TITLE, "score." + pendingExportFormat);
                startActivityForResult(intent, REQ_CREATE_DOCUMENT);
            }
        });
        builder.setNegativeButton(AppI18n.t("file.close"), null);
        builder.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_OPEN_DOCUMENT) {
            try {
                TGSong loaded = fileService.openFromUri(this, uri);
                String name = ChordCraftFileService.getDisplayName(this, uri);
                store.setSong(loaded, name);
            } catch (Exception e) {
                Toast.makeText(this, AppI18n.t("file.errOpenFailed") + " " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQ_CREATE_DOCUMENT) {
            try {
                fileService.saveToUri(this, uri, store.getSong(), pendingExportFormat);
                store.clearDirty();
                updateToolbarAndStatus();
            } catch (Exception e) {
                Toast.makeText(this, AppI18n.t("file.errExportFailed") + " " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean isWideLayout() {
        Configuration cfg = getResources().getConfiguration();
        if (cfg.screenWidthDp > 0) {
            return cfg.screenWidthDp >= 900;
        }
        float density = Math.max(1f, getResources().getDisplayMetrics().density);
        return (getResources().getDisplayMetrics().widthPixels / density) >= 900f;
    }

    @Override
    public void onDocumentChanged(int songVersion, int revision) {
        runOnUiThread(() -> {
            // Opening a file / resetting the demo replaces the TGSong instance; the canvas and the
            // sequencer hold their own reference, so they have to be re-bound (otherwise the old
            // score kept being displayed after a load).
            if (scoreCanvas.getSong() != store.getSong()) {
                syncSongToViews();
            } else {
                scoreCanvas.updateTablature();
                rebuildSidebarItems();
            }
            updateToolbarAndStatus();
            if ("ascii".equals(activeTrayTab) && trayExpanded) {
                asciiTextView.setText(AsciiTabRenderer.renderAsciiTab(
                        store.getSong(), store.getActiveTrackNumber(), 1, 8));
            }
        });
    }

    @Override
    public void onCaretChanged(int measureNumber, int beatIndex, int stringNumber, int voiceIndex, int activeTrackNumber) {
        runOnUiThread(() -> {
            TGBeat beat = store.getCurrentBeat();
            long beatStart = beat != null ? beat.getStart() : 0L;
            scoreCanvas.setCaretPosition(activeTrackNumber, measureNumber, beatStart, stringNumber);
            playbackBridge.setActiveTrackNumber(activeTrackNumber);
            updateToolbarAndStatus();
        });
    }

    @Override
    public void onPlaybackRevisionChanged(int playbackRevision) {
        // Keep the sequencer in sync with the current song after edits / undo / redo.
        runOnUiThread(() -> playbackBridge.syncSongAndChannels());
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying, int measureNumber, int beatIndex) {
        runOnUiThread(() -> {
            scoreCanvas.setPlaybackPosition(isPlaying, measureNumber, beatIndex);
            updateToolbarAndStatus();
        });
    }

    @Override
    public void onLanguageChanged(String language) {
        runOnUiThread(this::applyLocalizedTexts);
    }

    @Override
    protected void onDestroy() {
        store.removeListener(this);
        playbackBridge.removePlaybackStateListener(this);
        AppI18n.getInstance().removeListener(this);
        playbackBridge.release();
        localApiServer.stop();
        super.onDestroy();
    }
}
