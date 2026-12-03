package com.chordcraft.android.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

/**
 * macOS system button supporting PRIMARY (#0a84ff), SECONDARY (#3a3a3c),
 * DANGER (#ff453a), and GHOST variants with 6dp radius, 6dp/14dp padding,
 * 13sp medium sans text, and color-only 200ms hover/press/disabled transitions.
 */
public class MacSystemButton extends LinearLayout {

    public enum Variant {
        PRIMARY,
        SECONDARY,
        DANGER,
        GHOST
    }

    private final TextView iconView;
    private final TextView labelView;
    private GradientDrawable bgDrawable;

    private Variant variant = Variant.PRIMARY;
    private boolean compact = false;
    private boolean hovered = false;
    private boolean pressedState = false;

    private int currentBgColor = MacOSTheme.Colors.SYSTEM_BLUE;
    private int currentTextColor = MacOSTheme.Colors.TEXT_ON_ACCENT;
    private ValueAnimator bgAnimator;
    private ValueAnimator textAnimator;

    public MacSystemButton(Context context) {
        this(context, null);
    }

    public MacSystemButton(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MacSystemButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);

        iconView = new TextView(context);
        iconView.setVisibility(GONE);
        MacOSTheme.Fonts.applySans(iconView, MacOSTheme.Fonts.BUTTON_SP, true, currentTextColor);

        labelView = new TextView(context);
        labelView.setMaxLines(1);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setVisibility(GONE);
        MacOSTheme.Fonts.applySans(labelView, MacOSTheme.Fonts.BUTTON_SP, true, currentTextColor);

        LayoutParams iconLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        iconLp.rightMargin = MacOSTheme.dpInt(context, 6);
        addView(iconView, iconLp);
        addView(labelView, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        applyPadding();
        initBackground();
        setupInteractions();
        applyColors(false);
    }

    private void initBackground() {
        bgDrawable = MacOSTheme.roundedRect(
                getContext(),
                currentBgColor,
                MacOSTheme.Radii.BUTTON_DP,
                MacOSTheme.Colors.TRANSPARENT,
                MacOSTheme.Spacing.BORDER_WIDTH_DP
        );
        setBackground(bgDrawable);
    }

    private void setupInteractions() {
        setOnHoverListener((v, event) -> {
            if (!isEnabled()) {
                return false;
            }
            int action = event.getAction();
            if (action == MotionEvent.ACTION_HOVER_ENTER) {
                hovered = true;
                applyColors(true);
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                hovered = false;
                applyColors(true);
            }
            return false;
        });

        setOnTouchListener((v, event) -> {
            if (!isEnabled()) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pressedState = true;
                applyColors(true);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                pressedState = false;
                applyColors(true);
            }
            return false;
        });
    }

    public void setLabel(String label) {
        if (label != null && !label.isEmpty()) {
            labelView.setText(label);
            labelView.setVisibility(View.VISIBLE);
        } else {
            labelView.setText("");
            labelView.setVisibility(View.GONE);
        }
        updateIconMargin();
    }

    public void setIcon(String icon) {
        if (icon != null && !icon.isEmpty()) {
            iconView.setText(icon);
            iconView.setVisibility(View.VISIBLE);
        } else {
            iconView.setText("");
            iconView.setVisibility(View.GONE);
        }
        updateIconMargin();
    }

    private void updateIconMargin() {
        LayoutParams lp = (LayoutParams) iconView.getLayoutParams();
        lp.rightMargin = (iconView.getVisibility() == VISIBLE && labelView.getVisibility() == VISIBLE)
                ? MacOSTheme.dpInt(getContext(), 6)
                : 0;
        iconView.setLayoutParams(lp);
    }

    public void setVariant(Variant variant) {
        this.variant = variant != null ? variant : Variant.PRIMARY;
        applyColors(false);
    }

    public Variant getVariant() {
        return variant;
    }

    public void setCompact(boolean compact) {
        this.compact = compact;
        applyPadding();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hovered = false;
            pressedState = false;
        }
        applyColors(true);
    }

    private void applyPadding() {
        int pv = MacOSTheme.dpInt(getContext(), compact ? 4 : MacOSTheme.Spacing.BUTTON_PADDING_V_DP);
        int ph = MacOSTheme.dpInt(getContext(), compact ? 10 : MacOSTheme.Spacing.BUTTON_PADDING_H_DP);
        setPadding(ph, pv, ph, pv);
    }

    private int resolveTargetBg() {
        if (!isEnabled()) {
            return variant == Variant.GHOST
                    ? MacOSTheme.Colors.TRANSPARENT
                    : MacOSTheme.Colors.DISABLED_SURFACE;
        }
        switch (variant) {
            case SECONDARY:
                if (pressedState) return MacOSTheme.Colors.SECONDARY_PRESSED;
                if (hovered) return MacOSTheme.Colors.SECONDARY_HOVER;
                return MacOSTheme.Colors.SECONDARY_BG;
            case DANGER:
                if (pressedState) return MacOSTheme.Colors.SYSTEM_RED_PRESSED;
                if (hovered) return MacOSTheme.Colors.SYSTEM_RED_HOVER;
                return MacOSTheme.Colors.SYSTEM_RED;
            case GHOST:
                if (pressedState) return MacOSTheme.Colors.PRESSED_WHITE_12;
                if (hovered) return MacOSTheme.Colors.HOVER_WHITE_8;
                return MacOSTheme.Colors.TRANSPARENT;
            case PRIMARY:
            default:
                if (pressedState) return MacOSTheme.Colors.SYSTEM_BLUE_PRESSED;
                if (hovered) return MacOSTheme.Colors.SYSTEM_BLUE_HOVER;
                return MacOSTheme.Colors.SYSTEM_BLUE;
        }
    }

    private int resolveTargetTextColor() {
        if (!isEnabled()) {
            return MacOSTheme.Colors.TEXT_DISABLED;
        }
        if (variant == Variant.SECONDARY || variant == Variant.GHOST) {
            return MacOSTheme.Colors.TEXT_PRIMARY;
        }
        return MacOSTheme.Colors.TEXT_ON_ACCENT;
    }

    private int resolveBorderColor() {
        if (!isEnabled()) {
            return variant == Variant.GHOST
                    ? MacOSTheme.Colors.TRANSPARENT
                    : MacOSTheme.Colors.BORDER_SUBTLE;
        }
        return variant == Variant.SECONDARY
                ? MacOSTheme.Colors.BORDER_DEFAULT
                : MacOSTheme.Colors.TRANSPARENT;
    }

    private void applyColors(boolean animate) {
        int targetBg = resolveTargetBg();
        int targetText = resolveTargetTextColor();
        int borderColor = resolveBorderColor();
        int strokePx = borderColor == MacOSTheme.Colors.TRANSPARENT
                ? 0
                : Math.max(1, MacOSTheme.dpInt(getContext(), MacOSTheme.Spacing.BORDER_WIDTH_DP));
        bgDrawable.setStroke(strokePx, borderColor);

        if (bgAnimator != null) {
            bgAnimator.cancel();
        }
        if (textAnimator != null) {
            textAnimator.cancel();
        }

        if (!animate) {
            currentBgColor = targetBg;
            currentTextColor = targetText;
            bgDrawable.setColor(targetBg);
            iconView.setTextColor(targetText);
            labelView.setTextColor(targetText);
            return;
        }

        bgAnimator = MacOSTheme.Motion.animateColor(currentBgColor, targetBg, color -> {
            currentBgColor = color;
            bgDrawable.setColor(color);
        });
        textAnimator = MacOSTheme.Motion.animateColor(currentTextColor, targetText, color -> {
            currentTextColor = color;
            iconView.setTextColor(color);
            labelView.setTextColor(color);
        });
    }
}
