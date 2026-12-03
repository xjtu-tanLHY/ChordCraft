package com.chordcraft.android.ui.components;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

/**
 * macOS dark surface panel / card with 14dp panel radius (or 10dp CARD variant),
 * #2c2c2e / #3a3a3c / vibrancy surfaces, and 1dp rgba(255,255,255,0.10) border.
 */
public class MacPanelView extends LinearLayout {

    public enum Variant {
        CONTENT,
        FLOATING,
        CARD,
        VIBRANCY
    }

    private final LinearLayout headerRow;
    private final TextView titleView;
    private final TextView subtitleView;
    private final LinearLayout contentContainer;

    private Variant variant = Variant.CONTENT;
    private int panelPaddingDp = MacOSTheme.Spacing.LG_DP;

    public MacPanelView(Context context) {
        this(context, null);
    }

    public MacPanelView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MacPanelView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);

        headerRow = new LinearLayout(context);
        headerRow.setOrientation(HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setVisibility(GONE);

        titleView = new TextView(context);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setVisibility(GONE);
        MacOSTheme.Fonts.applySans(titleView, MacOSTheme.Fonts.TITLE_SP, true, MacOSTheme.Colors.TEXT_PRIMARY);

        subtitleView = new TextView(context);
        subtitleView.setMaxLines(1);
        subtitleView.setVisibility(GONE);
        MacOSTheme.Fonts.applyMono(subtitleView, MacOSTheme.Fonts.MONO_SM_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);

        LayoutParams titleLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        headerRow.addView(titleView, titleLp);
        LayoutParams subLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subLp.leftMargin = MacOSTheme.dpInt(context, 8);
        headerRow.addView(subtitleView, subLp);

        LayoutParams headerLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = MacOSTheme.dpInt(context, MacOSTheme.Spacing.MD_DP);
        addView(headerRow, headerLp);

        contentContainer = new LinearLayout(context);
        contentContainer.setOrientation(VERTICAL);
        addView(contentContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        applyPadding();
        applyVariantStyle();
    }

    public void setVariant(Variant variant) {
        this.variant = variant != null ? variant : Variant.CONTENT;
        applyVariantStyle();
    }

    public void setTitle(String title) {
        if (title != null && !title.isEmpty()) {
            titleView.setText(title);
            titleView.setVisibility(VISIBLE);
        } else {
            titleView.setText("");
            titleView.setVisibility(GONE);
        }
        updateHeaderVisibility();
    }

    public void setSubtitle(String subtitle) {
        if (subtitle != null && !subtitle.isEmpty()) {
            subtitleView.setText(subtitle);
            subtitleView.setVisibility(VISIBLE);
        } else {
            subtitleView.setText("");
            subtitleView.setVisibility(GONE);
        }
        updateHeaderVisibility();
    }

    public void setPanelPaddingDp(int paddingDp) {
        this.panelPaddingDp = Math.max(0, paddingDp);
        applyPadding();
    }

    public LinearLayout getContentContainer() {
        return contentContainer;
    }

    public void addContentView(View child) {
        if (child != null) {
            contentContainer.addView(child);
        }
    }

    private void updateHeaderVisibility() {
        boolean show = titleView.getVisibility() == VISIBLE || subtitleView.getVisibility() == VISIBLE;
        headerRow.setVisibility(show ? VISIBLE : GONE);
    }

    private void applyPadding() {
        int pad = MacOSTheme.dpInt(getContext(), panelPaddingDp);
        setPadding(pad, pad, pad, pad);
    }

    private void applyVariantStyle() {
        int bg;
        float radiusDp;
        switch (variant) {
            case FLOATING:
                bg = MacOSTheme.Colors.LIGHT_GREY;
                radiusDp = MacOSTheme.Radii.PANEL_DP;
                break;
            case CARD:
                bg = MacOSTheme.Colors.MID_GREY;
                radiusDp = MacOSTheme.Radii.CARD_DP;
                break;
            case VIBRANCY:
                bg = MacOSTheme.Colors.VIBRANCY_BG;
                radiusDp = MacOSTheme.Radii.PANEL_DP;
                break;
            case CONTENT:
            default:
                bg = MacOSTheme.Colors.MID_GREY;
                radiusDp = MacOSTheme.Radii.PANEL_DP;
                break;
        }
        setBackground(MacOSTheme.roundedRect(
                getContext(),
                bg,
                radiusDp,
                MacOSTheme.Colors.BORDER_DEFAULT,
                MacOSTheme.Spacing.BORDER_WIDTH_DP
        ));
    }
}
