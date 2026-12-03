package com.chordcraft.android.ui.panels;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.chordcraft.android.api.LlmClientService;
import com.chordcraft.android.api.ScoreCompositionTools;
import com.chordcraft.android.core.ChordCraftDocumentStore;
import com.chordcraft.android.i18n.AppI18n;
import com.chordcraft.android.ui.components.MacPanelView;
import com.chordcraft.android.ui.components.MacSystemButton;
import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.List;

/**
 * AI Composer panel with provider/model badge, bilingual quick-prompt chips,
 * chat + tool badges + monospace ASCII tab cards, Send/Stop, and 1-click Undo AI Batch.
 */
public class LlmAssistantPanelView extends LinearLayout implements
        ChordCraftDocumentStore.DocumentListener,
        AppI18n.Listener {

    private final ChordCraftDocumentStore store;
    private final LlmClientService llmService;
    private final Runnable onOpenSettings;

    private final TextView titleView;
    private final TextView badgeView;
    private final TextView statusView;
    private final MacSystemButton clearBtn;
    private final MacSystemButton undoBtn;
    private final MacSystemButton settingsBtn;

    private final LinearLayout quickPromptsRow;
    private final ScrollView chatScroll;
    private final LinearLayout chatColumn;
    private final EditText inputBox;
    private final MacSystemButton sendStopBtn;

    public LlmAssistantPanelView(
            Context context,
            ChordCraftDocumentStore store,
            LlmClientService llmService,
            Runnable onOpenSettings
    ) {
        this(context, null, store, llmService, onOpenSettings);
    }

    public LlmAssistantPanelView(
            Context context,
            AttributeSet attrs,
            ChordCraftDocumentStore store,
            LlmClientService llmService,
            Runnable onOpenSettings
    ) {
        super(context, attrs);
        this.store = store;
        this.llmService = llmService;
        this.onOpenSettings = onOpenSettings;
        setOrientation(VERTICAL);
        setBackgroundColor(MacOSTheme.Colors.VIBRANCY_BG);
        int pad = MacOSTheme.dpInt(context, MacOSTheme.Spacing.MD_DP);
        setPadding(pad, pad, pad, pad);

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        MacOSTheme.Fonts.applySans(titleView, MacOSTheme.Fonts.TITLE_SP, true, MacOSTheme.Colors.TEXT_PRIMARY);
        header.addView(titleView, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        clearBtn = new MacSystemButton(context);
        clearBtn.setCompact(true);
        clearBtn.setVariant(MacSystemButton.Variant.GHOST);
        clearBtn.setOnClickListener(v -> {
            llmService.clearHistory();
            refreshChat();
        });
        header.addView(clearBtn);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Provider/Model badge + status + Undo AI Batch
        LinearLayout subRow = new LinearLayout(context);
        subRow.setOrientation(HORIZONTAL);
        subRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams subLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        subLp.topMargin = MacOSTheme.dpInt(context, 4);

        badgeView = new TextView(context);
        badgeView.setMaxLines(1);
        badgeView.setEllipsize(TextUtils.TruncateAt.END);
        MacOSTheme.Fonts.applyMono(badgeView, MacOSTheme.Fonts.CAPTION_SP, false, MacOSTheme.Colors.SYSTEM_BLUE);
        subRow.addView(badgeView, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        statusView = new TextView(context);
        MacOSTheme.Fonts.applySans(statusView, MacOSTheme.Fonts.CAPTION_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        subRow.addView(statusView);
        addView(subRow, subLp);

        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams actLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actLp.topMargin = MacOSTheme.dpInt(context, 6);

        undoBtn = new MacSystemButton(context);
        undoBtn.setCompact(true);
        undoBtn.setVariant(MacSystemButton.Variant.SECONDARY);
        undoBtn.setOnClickListener(v -> store.undo());

        settingsBtn = new MacSystemButton(context);
        settingsBtn.setCompact(true);
        settingsBtn.setVariant(MacSystemButton.Variant.GHOST);
        settingsBtn.setOnClickListener(v -> {
            if (onOpenSettings != null) onOpenSettings.run();
        });

        actionRow.addView(undoBtn);
        LayoutParams setLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        setLp.leftMargin = MacOSTheme.dpInt(context, 6);
        actionRow.addView(settingsBtn, setLp);
        addView(actionRow, actLp);

        // Quick prompts strip
        HorizontalScrollView promptScroll = new HorizontalScrollView(context);
        promptScroll.setHorizontalScrollBarEnabled(false);
        quickPromptsRow = new LinearLayout(context);
        quickPromptsRow.setOrientation(HORIZONTAL);
        promptScroll.addView(quickPromptsRow);
        LayoutParams pLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        pLp.topMargin = MacOSTheme.dpInt(context, 8);
        addView(promptScroll, pLp);

        // Chat scroll
        chatScroll = new ScrollView(context);
        chatColumn = new LinearLayout(context);
        chatColumn.setOrientation(VERTICAL);
        chatScroll.addView(chatColumn, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams csLp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
        csLp.topMargin = MacOSTheme.dpInt(context, 8);
        csLp.bottomMargin = MacOSTheme.dpInt(context, 8);
        addView(chatScroll, csLp);

        // Input row
        LinearLayout inputRow = new LinearLayout(context);
        inputRow.setOrientation(HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        inputBox = new EditText(context);
        inputBox.setMaxLines(3);
        MacOSTheme.Fonts.applySans(inputBox, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        inputBox.setHintTextColor(MacOSTheme.Colors.TEXT_DISABLED);
        inputBox.setBackground(MacOSTheme.roundedRect(
                context, MacOSTheme.Colors.MID_GREY, MacOSTheme.Radii.INPUT_DP,
                MacOSTheme.Colors.BORDER_DEFAULT, 1f));
        int inPad = MacOSTheme.dpInt(context, 10);
        inputBox.setPadding(inPad, inPad, inPad, inPad);

        sendStopBtn = new MacSystemButton(context);
        sendStopBtn.setVariant(MacSystemButton.Variant.PRIMARY);
        sendStopBtn.setOnClickListener(v -> onSendOrStop());

        inputRow.addView(inputBox, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        LayoutParams btnLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        btnLp.leftMargin = MacOSTheme.dpInt(context, 8);
        inputRow.addView(sendStopBtn, btnLp);
        addView(inputRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        applyLocalizedTexts();
        refreshHeader();
        refreshChat();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        store.addListener(this);
        AppI18n.getInstance().addListener(this);
        refreshHeader();
    }

    @Override
    protected void onDetachedFromWindow() {
        store.removeListener(this);
        AppI18n.getInstance().removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onDocumentChanged(int songVersion, int revision) {
        post(this::refreshHeader);
    }

    @Override
    public void onLanguageChanged(String language) {
        post(() -> {
            applyLocalizedTexts();
            refreshHeader();
            refreshChat();
        });
    }

    private void applyLocalizedTexts() {
        titleView.setText(AppI18n.t("ai.title"));
        clearBtn.setLabel(AppI18n.t("ai.clear"));
        undoBtn.setLabel(AppI18n.t("ai.undoBatch"));
        settingsBtn.setLabel(AppI18n.t("ai.configureKey"));
        inputBox.setHint(AppI18n.t("ai.inputPlaceholder"));
        rebuildQuickPrompts();
    }

    private void rebuildQuickPrompts() {
        quickPromptsRow.removeAllViews();
        String[] keys = {"ai.prompt.1", "ai.prompt.2", "ai.prompt.3", "ai.prompt.4"};
        int gap = MacOSTheme.dpInt(getContext(), 6);
        for (int i = 0; i < keys.length; i++) {
            final String text = AppI18n.t(keys[i]);
            MacSystemButton chip = new MacSystemButton(getContext());
            chip.setCompact(true);
            chip.setVariant(MacSystemButton.Variant.SECONDARY);
            chip.setLabel(text);
            chip.setOnClickListener(v -> {
                inputBox.setText(text);
                onSendOrStop();
            });
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = gap;
            quickPromptsRow.addView(chip, lp);
        }
    }

    public void refreshHeader() {
        LlmClientService.LlmConfig cfg = llmService.getConfig();
        badgeView.setText(cfg.presetId + " · " + cfg.model);
        boolean busy = llmService.isBusy();
        statusView.setText(busy ? AppI18n.t("ai.connecting") : AppI18n.t("ai.ready"));
        sendStopBtn.setLabel(busy ? AppI18n.t("ai.stop") : AppI18n.t("ai.send"));
        sendStopBtn.setVariant(busy ? MacSystemButton.Variant.DANGER : MacSystemButton.Variant.PRIMARY);
        undoBtn.setEnabled(store.canUndo());
    }

    private void refreshChat() {
        chatColumn.removeAllViews();
        List<LlmClientService.LlmChatMessage> history = llmService.getHistory();
        if (history.isEmpty()) {
            MacPanelView welcome = new MacPanelView(getContext());
            welcome.setVariant(MacPanelView.Variant.CARD);
            welcome.setTitle(AppI18n.t("ai.welcomeTitle"));
            TextView desc = new TextView(getContext());
            desc.setText(AppI18n.t("ai.welcomeDesc"));
            MacOSTheme.Fonts.applySans(desc, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
            welcome.addContentView(desc);
            chatColumn.addView(welcome);
            return;
        }

        int gap = MacOSTheme.dpInt(getContext(), 8);
        for (int i = 0; i < history.size(); i++) {
            LlmClientService.LlmChatMessage msg = history.get(i);
            MacPanelView card = new MacPanelView(getContext());
            card.setVariant("user".equals(msg.role) ? MacPanelView.Variant.FLOATING : MacPanelView.Variant.CARD);
            card.setPanelPaddingDp(10);

            String roleLabel = "user".equals(msg.role)
                    ? AppI18n.t("ai.you")
                    : ("tool".equals(msg.role) ? (AppI18n.t("ai.toolsPrefix") + ": " + msg.toolName) : "AI");
            card.setTitle(roleLabel);

            if (!msg.content.isEmpty()) {
                TextView body = new TextView(getContext());
                body.setText(msg.content);
                int color = msg.isError ? MacOSTheme.Colors.SYSTEM_RED : MacOSTheme.Colors.TEXT_PRIMARY;
                MacOSTheme.Fonts.applySans(body, MacOSTheme.Fonts.CONTROL_SP, false, color);
                card.addContentView(body);
            }

            if (msg.tabPreview != null && !msg.tabPreview.isEmpty()) {
                TextView tab = new TextView(getContext());
                tab.setText(msg.tabPreview);
                MacOSTheme.Fonts.applyMono(tab, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
                tab.setBackgroundColor(MacOSTheme.Colors.DEEPEST_GREY);
                int tPad = MacOSTheme.dpInt(getContext(), 8);
                tab.setPadding(tPad, tPad, tPad, tPad);
                LayoutParams tLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                tLp.topMargin = MacOSTheme.dpInt(getContext(), 6);
                card.addContentView(tab);
            }

            LayoutParams cLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) cLp.topMargin = gap;
            chatColumn.addView(card, cLp);
        }

        chatScroll.post(() -> chatScroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void onSendOrStop() {
        if (llmService.isBusy()) {
            llmService.cancel();
            statusView.setText(AppI18n.t("ai.cancelling"));
            return;
        }
        String text = inputBox.getText().toString().trim();
        if (text.isEmpty()) return;
        inputBox.setText("");

        new Thread(() -> {
            llmService.sendUserMessage(text, new LlmClientService.LlmAgentCallbacks() {
                @Override
                public void onMessageAdded(LlmClientService.LlmChatMessage message) {
                    post(() -> {
                        refreshHeader();
                        refreshChat();
                    });
                }

                @Override
                public void onToolExecuted(ScoreCompositionTools.ToolExecutionResult result) {
                    post(() -> refreshHeader());
                }

                @Override
                public void onStatusChange(String status) {
                    post(() -> {
                        refreshHeader();
                        if (status != null && !status.isEmpty()) {
                            statusView.setText(status);
                        }
                    });
                }
            });
            post(() -> {
                refreshHeader();
                refreshChat();
            });
        }, "ChordCraft-LLM").start();
    }
}
