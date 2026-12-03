package com.chordcraft.android.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

/**
 * macOS standard 44dp list row with 12dp horizontal padding, 6dp radius,
 * 1dp 8% white bottom divider, hover white 6%, selected blue 18%,
 * left icon + label, and right 13sp 60% white detail text.
 */
public class MacListRowView extends FrameLayout {

    private final LinearLayout rowContent;
    private final TextView iconView;
    private final TextView labelView;
    private final TextView detailView;
    private final FrameLayout trailingSlot;
    private final View dividerView;
    private final GradientDrawable rowBgDrawable;

    private boolean selectedState = false;
    private boolean hovered = false;
    private boolean pressedState = false;
    private boolean detailMono = false;
    private boolean hasCustomIconColor = false;
    private int customIconColor = MacOSTheme.Colors.TEXT_SECONDARY;

    private int currentBgColor = MacOSTheme.Colors.TRANSPARENT;
    private ValueAnimator bgAnimator;

    public MacListRowView(Context context) {
        this(context, null);
    }

    public MacListRowView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MacListRowView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClickable(true);
        setFocusable(true);

        int rowHeight = MacOSTheme.dpInt(context, MacOSTheme.Spacing.ROW_HEIGHT_DP);
        int padH = MacOSTheme.dpInt(context, MacOSTheme.Spacing.ROW_PADDING_H_DP);

        rowBgDrawable = MacOSTheme.roundedRect(
                context,
                currentBgColor,
                MacOSTheme.Radii.ROW_DP,
                MacOSTheme.Colors.TRANSPARENT,
                0f
        );

        rowContent = new LinearLayout(context);
        rowContent.setOrientation(LinearLayout.HORIZONTAL);
        rowContent.setGravity(Gravity.CENTER_VERTICAL);
        rowContent.setPadding(padH, 0, padH, 0);
        rowContent.setBackground(rowBgDrawable);
        addView(rowContent, new LayoutParams(LayoutParams.MATCH_PARENT, rowHeight));

        iconView = new TextView(context);
        iconView.setGravity(Gravity.CENTER);
        iconView.setVisibility(GONE);
        MacOSTheme.Fonts.applySans(iconView, MacOSTheme.Fonts.BODY_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                MacOSTheme.dpInt(context, 20),
                LayoutParams.WRAP_CONTENT
        );
        iconLp.rightMargin = MacOSTheme.dpInt(context, 10);
        rowContent.addView(iconView, iconLp);

        labelView = new TextView(context);
        labelView.setMaxLines(1);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        MacOSTheme.Fonts.applySans(labelView, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_PRIMARY);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        rowContent.addView(labelView, labelLp);

        detailView = new TextView(context);
        detailView.setMaxLines(1);
        detailView.setEllipsize(TextUtils.TruncateAt.END);
        detailView.setVisibility(GONE);
        MacOSTheme.Fonts.applySans(detailView, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
        );
        detailLp.leftMargin = MacOSTheme.dpInt(context, 10);
        rowContent.addView(detailView, detailLp);

        trailingSlot = new FrameLayout(context);
        trailingSlot.setVisibility(GONE);
        LinearLayout.LayoutParams trailingLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
        );
        trailingLp.leftMargin = MacOSTheme.dpInt(context, 10);
        rowContent.addView(trailingSlot, trailingLp);

        dividerView = new View(context);
        dividerView.setBackgroundColor(MacOSTheme.Colors.DIVIDER);
        LayoutParams divLp = new LayoutParams(
                LayoutParams.MATCH_PARENT,
                Math.max(1, MacOSTheme.dpInt(context, MacOSTheme.Spacing.BORDER_WIDTH_DP))
        );
        divLp.gravity = Gravity.BOTTOM;
        divLp.leftMargin = padH;
        divLp.rightMargin = padH;
        addView(dividerView, divLp);

        setupInteractions();
        applyState(false);
    }

    private void setupInteractions() {
        setOnHoverListener((v, event) -> {
            if (!isEnabled()) return false;
            int action = event.getAction();
            if (action == MotionEvent.ACTION_HOVER_ENTER) {
                hovered = true;
                applyState(true);
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                hovered = false;
                applyState(true);
            }
            return false;
        });

        setOnTouchListener((v, event) -> {
            if (!isEnabled()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pressedState = true;
                applyState(true);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                pressedState = false;
                applyState(true);
            }
            return false;
        });
    }

    public void setLabel(String label) {
        labelView.setText(label != null ? label : "");
    }

    public void setIcon(String icon) {
        if (icon != null && !icon.isEmpty()) {
            iconView.setText(icon);
            iconView.setVisibility(VISIBLE);
        } else {
            iconView.setText("");
            iconView.setVisibility(GONE);
        }
    }

    public void setCustomIconColor(int color) {
        this.hasCustomIconColor = true;
        this.customIconColor = color;
        applyState(false);
    }

    public void clearCustomIconColor() {
        this.hasCustomIconColor = false;
        applyState(false);
    }

    public void setDetail(String detail) {
        if (detail != null && !detail.isEmpty()) {
            detailView.setText(detail);
            detailView.setVisibility(VISIBLE);
        } else {
            detailView.setText("");
            detailView.setVisibility(GONE);
        }
    }

    public void setDetailMono(boolean mono) {
        this.detailMono = mono;
        if (mono) {
            MacOSTheme.Fonts.applyMono(
                    detailView,
                    MacOSTheme.Fonts.CONTROL_SP,
                    false,
                    isEnabled() ? MacOSTheme.Colors.TEXT_SECONDARY : MacOSTheme.Colors.TEXT_DISABLED
            );
        } else {
            MacOSTheme.Fonts.applySans(
                    detailView,
                    MacOSTheme.Fonts.CONTROL_SP,
                    false,
                    isEnabled() ? MacOSTheme.Colors.TEXT_SECONDARY : MacOSTheme.Colors.TEXT_DISABLED
            );
        }
    }

    public void setRowSelected(boolean selected) {
        this.selectedState = selected;
        applyState(true);
    }

    public void setShowDivider(boolean show) {
        dividerView.setVisibility(show ? VISIBLE : GONE);
    }

    public void setTrailingView(View view) {
        trailingSlot.removeAllViews();
        if (view != null) {
            trailingSlot.addView(view);
            trailingSlot.setVisibility(VISIBLE);
        } else {
            trailingSlot.setVisibility(GONE);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hovered = false;
            pressedState = false;
        }
        applyState(true);
    }

    private int resolveTargetBg() {
        if (!isEnabled()) return MacOSTheme.Colors.TRANSPARENT;
        if (selectedState) return MacOSTheme.Colors.SELECTION_BLUE_FILL;
        if (pressedState) return MacOSTheme.Colors.PRESSED_WHITE_12;
        if (hovered) return MacOSTheme.Colors.HOVER_WHITE_6;
        return MacOSTheme.Colors.TRANSPARENT;
    }

    private void applyState(boolean animate) {
        int targetBg = resolveTargetBg();
        int labelColor = isEnabled() ? MacOSTheme.Colors.TEXT_PRIMARY : MacOSTheme.Colors.TEXT_DISABLED;
        int detailColor = isEnabled() ? MacOSTheme.Colors.TEXT_SECONDARY : MacOSTheme.Colors.TEXT_DISABLED;
        int iconColor = !isEnabled()
                ? MacOSTheme.Colors.TEXT_DISABLED
                : (hasCustomIconColor
                    ? customIconColor
                    : (selectedState ? MacOSTheme.Colors.SYSTEM_BLUE : MacOSTheme.Colors.TEXT_SECONDARY));

        labelView.setTypeface(MacOSTheme.Fonts.SANS,
                selectedState ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        labelView.setTextColor(labelColor);
        detailView.setTextColor(detailColor);
        iconView.setTextColor(iconColor);

        if (bgAnimator != null) bgAnimator.cancel();
        if (!animate) {
            currentBgColor = targetBg;
            rowBgDrawable.setColor(targetBg);
            return;
        }
        bgAnimator = MacOSTheme.Motion.animateColor(currentBgColor, targetBg, c -> {
            currentBgColor = c;
            rowBgDrawable.setColor(c);
        });
    }
}
