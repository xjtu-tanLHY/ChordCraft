package com.chordcraft.android.ui.theme;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

/**
 * macOS Frosted Glass (Dark) Design System Tokens for ChordCraft Android.
 * Exact constants for colors, typography, radii, spacing, and color-only motion.
 */
public final class MacOSTheme {

    private MacOSTheme() {
    }

    public static final class Colors {
        private Colors() {
        }

        // Base surfaces (Deepest -> Mid -> Light -> Vibrancy)
        public static final int DEEPEST_GREY = 0xFF1C1C1E;
        public static final int WINDOW_BG = 0xFF1C1C1E;
        public static final int SIDEBAR_BASE = 0xFF1C1C1E;

        public static final int MID_GREY = 0xFF2C2C2E;
        public static final int CONTENT_BG = 0xFF2C2C2E;
        public static final int LIST_ROW_BG = 0xFF2C2C2E;

        public static final int LIGHT_GREY = 0xFF3A3A3C;
        public static final int TOOLBAR_BG = 0xFF3A3A3C;
        public static final int FLOATING_PANEL_BG = 0xFF3A3A3C;

        public static final int VIBRANCY_BG = 0xCC1C1C1E;
        public static final int TRANSPARENT = 0x00000000;

        // System accent & semantic colors
        public static final int SYSTEM_BLUE = 0xFF0A84FF;
        public static final int SYSTEM_BLUE_HOVER = 0xFF2491FF;
        public static final int SYSTEM_BLUE_PRESSED = 0xFF0070E0;

        public static final int SYSTEM_GREEN = 0xFF30D158;
        public static final int SYSTEM_ORANGE = 0xFFFF9F0A;

        public static final int SYSTEM_RED = 0xFFFF453A;
        public static final int SYSTEM_RED_HOVER = 0xFFFF5E54;
        public static final int SYSTEM_RED_PRESSED = 0xFFE0382E;

        // Interactive button neutral hover/pressed shades
        public static final int SECONDARY_BG = 0xFF3A3A3C;
        public static final int SECONDARY_HOVER = 0xFF48484A;
        public static final int SECONDARY_PRESSED = 0xFF2C2C2E;

        // Interactive overlay fills
        public static final int SELECTION_BLUE_FILL = 0x2E0A84FF;
        public static final int HOVER_WHITE_8 = 0x14FFFFFF;
        public static final int HOVER_WHITE_6 = 0x0FFFFFFF;
        public static final int PRESSED_WHITE_12 = 0x1FFFFFFF;
        public static final int SEGMENT_TRACK_BG = 0x0FFFFFFF;
        public static final int DISABLED_SURFACE = 0x14FFFFFF;

        // Text hierarchy
        public static final int TEXT_PRIMARY = 0xEBFFFFFF;
        public static final int TEXT_SECONDARY = 0x99FFFFFF;
        public static final int TEXT_DISABLED = 0x66FFFFFF;
        public static final int TEXT_ON_ACCENT = 0xFFFFFFFF;

        // Borders & hairlines (strictly 1dp, alpha 8% - 12%)
        public static final int DIVIDER = 0x14FFFFFF;
        public static final int BORDER_SUBTLE = 0x14FFFFFF;
        public static final int BORDER_DEFAULT = 0x1AFFFFFF;
        public static final int BORDER_STRONG = 0x1FFFFFFF;
    }

    public static final class Fonts {
        private Fonts() {
        }

        public static final Typeface SERIF = Typeface.SERIF;
        public static final Typeface SANS = Typeface.SANS_SERIF;
        public static final Typeface MONO = Typeface.MONOSPACE;

        // Serif scale (window titles & major headings)
        public static final float DISPLAY_SP = 40f;
        public static final float HEADING_SP = 32f;
        public static final float TOOLBAR_TITLE_SP = 13f;

        // Sans scale (controls & body)
        public static final float TITLE_SP = 17f;
        public static final float BODY_SP = 15f;
        public static final float CONTROL_SP = 13f;
        public static final float BUTTON_SP = 13f;
        public static final float CAPTION_SP = 11f;

        // Mono scale (code, tablature & numeric values)
        public static final float MONO_SM_SP = 12f;
        public static final float MONO_MD_SP = 13f;

        public static void applySerif(TextView view, float sizeSp, boolean bold, int color) {
            view.setTypeface(SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
            view.setTextColor(color);
        }

        public static void applySans(TextView view, float sizeSp, boolean bold, int color) {
            view.setTypeface(SANS, bold ? Typeface.BOLD : Typeface.NORMAL);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
            view.setTextColor(color);
        }

        public static void applyMono(TextView view, float sizeSp, boolean bold, int color) {
            view.setTypeface(MONO, bold ? Typeface.BOLD : Typeface.NORMAL);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
            view.setTextColor(color);
        }
    }

    public static final class Radii {
        private Radii() {
        }

        public static final float CARD_DP = 10f;
        public static final float BUTTON_DP = 6f;
        public static final float INPUT_DP = 6f;
        public static final float ROW_DP = 6f;
        public static final float SEGMENT_TRACK_DP = 8f;
        public static final float SEGMENT_THUMB_DP = 6f;
        public static final float PANEL_DP = 14f;
        public static final float PILL_DP = 999f;
    }

    public static final class Spacing {
        private Spacing() {
        }

        public static final int XS_DP = 4;
        public static final int SM_DP = 6;
        public static final int MD_DP = 12;
        public static final int LG_DP = 16;
        public static final int XL_DP = 24;

        // Component structural dimensions (dp)
        public static final int BORDER_WIDTH_DP = 1;
        public static final int SIDEBAR_WIDTH_DP = 240;
        public static final int SIDEBAR_PADDING_DP = 12;
        public static final int TOOLBAR_HEIGHT_DP = 52;
        public static final int ROW_HEIGHT_DP = 44;
        public static final int ROW_PADDING_H_DP = 12;
        public static final int SEGMENT_HEIGHT_DP = 28;
        public static final int BUTTON_PADDING_V_DP = 6;
        public static final int BUTTON_PADDING_H_DP = 14;
        public static final int TRAFFIC_LIGHT_SIZE_DP = 12;
        public static final int TRAFFIC_LIGHT_GAP_DP = 8;
        public static final int VIBRANCY_BLUR_DP = 40;
    }

    public static final class Motion {
        private Motion() {
        }

        public static final long DURATION_MS = 200L;

        public interface ColorConsumer {
            void accept(int color);
        }

        /**
         * Color-only 200ms EaseOut transition (no translate or scale animations).
         */
        public static ValueAnimator animateColor(int fromColor, int toColor, ColorConsumer consumer) {
            if (fromColor == toColor) {
                consumer.accept(toColor);
                return null;
            }
            ValueAnimator animator = ValueAnimator.ofObject(new ArgbEvaluator(), fromColor, toColor);
            animator.setDuration(DURATION_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(anim -> {
                Object value = anim.getAnimatedValue();
                if (value instanceof Integer) {
                    consumer.accept((Integer) value);
                }
            });
            animator.start();
            return animator;
        }
    }

    public static float dp(Context context, float dpValue) {
        return dpValue * context.getResources().getDisplayMetrics().density;
    }

    public static int dpInt(Context context, float dpValue) {
        return Math.round(dp(context, dpValue));
    }

    public static GradientDrawable roundedRect(
            Context context,
            int fillColor,
            float radiusDp,
            int strokeColor,
            float strokeDp
    ) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (strokeDp > 0f && strokeColor != Colors.TRANSPARENT) {
            drawable.setStroke(Math.max(1, dpInt(context, strokeDp)), strokeColor);
        }
        return drawable;
    }
}
