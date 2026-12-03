package com.chordcraft.android.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * macOS 28dp segmented control with rgba(255,255,255,0.06) track,
 * 8dp track radius, #3a3a3c active segment with 6dp radius, and 11sp medium text.
 */
public class MacSegmentedControlView extends LinearLayout {

    public static final class SegmentOption {
        public final String id;
        public final String label;
        public final String icon;

        public SegmentOption(String id, String label) {
            this(id, label, null);
        }

        public SegmentOption(String id, String label, String icon) {
            this.id = id != null ? id : "";
            this.label = label != null ? label : "";
            this.icon = icon;
        }
    }

    public interface OnSelectListener {
        void onSelect(String id);
    }

    private final List<SegmentOption> options = new ArrayList<>();
    private final List<SegmentItemView> itemViews = new ArrayList<>();
    private String selectedId = "";
    private boolean fullWidth = false;
    private OnSelectListener onSelectListener;

    public MacSegmentedControlView(Context context) {
        this(context, null);
    }

    public MacSegmentedControlView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MacSegmentedControlView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int pad = MacOSTheme.dpInt(context, 2);
        setPadding(pad, pad, pad, pad);
        setMinimumHeight(MacOSTheme.dpInt(context, MacOSTheme.Spacing.SEGMENT_HEIGHT_DP));

        setBackground(MacOSTheme.roundedRect(
                context,
                MacOSTheme.Colors.SEGMENT_TRACK_BG,
                MacOSTheme.Radii.SEGMENT_TRACK_DP,
                MacOSTheme.Colors.BORDER_SUBTLE,
                MacOSTheme.Spacing.BORDER_WIDTH_DP
        ));
    }

    public void setOptions(List<SegmentOption> newOptions) {
        options.clear();
        if (newOptions != null) {
            options.addAll(newOptions);
        }
        rebuildItems();
    }

    public void setSelectedId(String id) {
        this.selectedId = id != null ? id : "";
        for (SegmentItemView itemView : itemViews) {
            itemView.setActive(this.selectedId.equals(itemView.option.id), true);
        }
    }

    public String getSelectedId() {
        return selectedId;
    }

    public void setFullWidth(boolean fullWidth) {
        this.fullWidth = fullWidth;
        rebuildItems();
    }

    public void setOnSelectListener(OnSelectListener listener) {
        this.onSelectListener = listener;
    }

    private void rebuildItems() {
        removeAllViews();
        itemViews.clear();
        int gap = MacOSTheme.dpInt(getContext(), 2);
        int itemHeight = MacOSTheme.dpInt(getContext(), MacOSTheme.Spacing.SEGMENT_HEIGHT_DP - 4);

        for (int i = 0; i < options.size(); i++) {
            SegmentOption opt = options.get(i);
            SegmentItemView itemView = new SegmentItemView(getContext(), opt);
            itemView.setActive(selectedId.equals(opt.id), false);
            itemView.setOnClickListener(v -> {
                if (!opt.id.equals(selectedId)) {
                    setSelectedId(opt.id);
                }
                if (onSelectListener != null) {
                    onSelectListener.onSelect(opt.id);
                }
            });

            LayoutParams lp = fullWidth
                    ? new LayoutParams(0, itemHeight, 1f)
                    : new LayoutParams(LayoutParams.WRAP_CONTENT, itemHeight);
            if (i > 0) {
                lp.leftMargin = gap;
            }
            addView(itemView, lp);
            itemViews.add(itemView);
        }
    }

    private static final class SegmentItemView extends LinearLayout {
        final SegmentOption option;
        private final TextView iconView;
        private final TextView labelView;
        private final GradientDrawable bgDrawable;
        private boolean active = false;
        private boolean hovered = false;
        private int currentBg = MacOSTheme.Colors.TRANSPARENT;
        private int currentText = MacOSTheme.Colors.TEXT_SECONDARY;
        private ValueAnimator bgAnim;
        private ValueAnimator textAnim;

        SegmentItemView(Context context, SegmentOption option) {
            super(context);
            this.option = option;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setClickable(true);
            setFocusable(true);

            int ph = MacOSTheme.dpInt(context, 10);
            setPadding(ph, 0, ph, 0);

            bgDrawable = MacOSTheme.roundedRect(
                    context,
                    currentBg,
                    MacOSTheme.Radii.SEGMENT_THUMB_DP,
                    MacOSTheme.Colors.TRANSPARENT,
                    MacOSTheme.Spacing.BORDER_WIDTH_DP
            );
            setBackground(bgDrawable);

            iconView = new TextView(context);
            MacOSTheme.Fonts.applySans(iconView, MacOSTheme.Fonts.CAPTION_SP, true, currentText);
            if (option.icon != null && !option.icon.isEmpty()) {
                iconView.setText(option.icon);
                LayoutParams iconLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                iconLp.rightMargin = MacOSTheme.dpInt(context, 4);
                addView(iconView, iconLp);
            } else {
                iconView.setVisibility(GONE);
            }

            labelView = new TextView(context);
            labelView.setText(option.label);
            labelView.setMaxLines(1);
            labelView.setEllipsize(TextUtils.TruncateAt.END);
            MacOSTheme.Fonts.applySans(labelView, MacOSTheme.Fonts.CAPTION_SP, true, currentText);
            addView(labelView, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

            setOnHoverListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_HOVER_ENTER) {
                    hovered = true;
                    updateVisuals(true);
                } else if (event.getAction() == MotionEvent.ACTION_HOVER_EXIT) {
                    hovered = false;
                    updateVisuals(true);
                }
                return false;
            });
        }

        void setActive(boolean active, boolean animate) {
            this.active = active;
            updateVisuals(animate);
        }

        private void updateVisuals(boolean animate) {
            int targetBg = active
                    ? MacOSTheme.Colors.LIGHT_GREY
                    : (hovered ? MacOSTheme.Colors.HOVER_WHITE_6 : MacOSTheme.Colors.TRANSPARENT);
            int targetText = active
                    ? MacOSTheme.Colors.TEXT_PRIMARY
                    : MacOSTheme.Colors.TEXT_SECONDARY;
            int borderColor = active
                    ? MacOSTheme.Colors.BORDER_SUBTLE
                    : MacOSTheme.Colors.TRANSPARENT;

            int strokePx = borderColor == MacOSTheme.Colors.TRANSPARENT
                    ? 0
                    : Math.max(1, MacOSTheme.dpInt(getContext(), MacOSTheme.Spacing.BORDER_WIDTH_DP));
            bgDrawable.setStroke(strokePx, borderColor);

            if (bgAnim != null) bgAnim.cancel();
            if (textAnim != null) textAnim.cancel();

            if (!animate) {
                currentBg = targetBg;
                currentText = targetText;
                bgDrawable.setColor(targetBg);
                iconView.setTextColor(targetText);
                labelView.setTextColor(targetText);
                return;
            }

            bgAnim = MacOSTheme.Motion.animateColor(currentBg, targetBg, c -> {
                currentBg = c;
                bgDrawable.setColor(c);
            });
            textAnim = MacOSTheme.Motion.animateColor(currentText, targetText, c -> {
                currentText = c;
                iconView.setTextColor(c);
                labelView.setTextColor(c);
            });
        }
    }
}
