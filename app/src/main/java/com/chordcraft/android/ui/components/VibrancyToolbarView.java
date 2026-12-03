package com.chordcraft.android.ui.components;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

/**
 * macOS 52dp top toolbar with #3a3a3c fill, 1dp bottom border, zero elevation/shadow,
 * left 12dp traffic-light dots, Serif 13sp title, and a right slot for tool buttons.
 */
public class VibrancyToolbarView extends LinearLayout {

    public interface TrafficLightListener {
        void onCloseClick();
        void onMinimizeClick();
        void onMaximizeClick();
    }

    private final LinearLayout rowContent;
    private final LinearLayout trafficLightsRow;
    private final LinearLayout titleContainer;
    private final TextView titleView;
    private final TextView subtitleView;
    private final LinearLayout rightSlot;

    private boolean showTrafficLights = true;
    private boolean compactMode = false;
    private TrafficLightListener trafficLightListener;

    public VibrancyToolbarView(Context context) {
        this(context, null);
    }

    public VibrancyToolbarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public VibrancyToolbarView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        setBackgroundColor(MacOSTheme.Colors.TOOLBAR_BG);
        setElevation(0f);

        rowContent = new LinearLayout(context);
        rowContent.setOrientation(HORIZONTAL);
        rowContent.setGravity(Gravity.CENTER_VERTICAL);
        addView(rowContent, new LayoutParams(
                LayoutParams.MATCH_PARENT,
                MacOSTheme.dpInt(context, MacOSTheme.Spacing.TOOLBAR_HEIGHT_DP - MacOSTheme.Spacing.BORDER_WIDTH_DP)
        ));

        View bottomBorder = new View(context);
        bottomBorder.setBackgroundColor(MacOSTheme.Colors.BORDER_DEFAULT);
        addView(bottomBorder, new LayoutParams(
                LayoutParams.MATCH_PARENT,
                Math.max(1, MacOSTheme.dpInt(context, MacOSTheme.Spacing.BORDER_WIDTH_DP))
        ));

        trafficLightsRow = new LinearLayout(context);
        trafficLightsRow.setOrientation(HORIZONTAL);
        trafficLightsRow.setGravity(Gravity.CENTER_VERTICAL);
        int dotSize = MacOSTheme.dpInt(context, MacOSTheme.Spacing.TRAFFIC_LIGHT_SIZE_DP);
        int dotGap = MacOSTheme.dpInt(context, MacOSTheme.Spacing.TRAFFIC_LIGHT_GAP_DP);

        trafficLightsRow.addView(createDot(MacOSTheme.Colors.SYSTEM_RED, () -> {
            if (trafficLightListener != null) trafficLightListener.onCloseClick();
        }), new LayoutParams(dotSize, dotSize));

        LayoutParams orangeLp = new LayoutParams(dotSize, dotSize);
        orangeLp.leftMargin = dotGap;
        trafficLightsRow.addView(createDot(MacOSTheme.Colors.SYSTEM_ORANGE, () -> {
            if (trafficLightListener != null) trafficLightListener.onMinimizeClick();
        }), orangeLp);

        LayoutParams greenLp = new LayoutParams(dotSize, dotSize);
        greenLp.leftMargin = dotGap;
        trafficLightsRow.addView(createDot(MacOSTheme.Colors.SYSTEM_GREEN, () -> {
            if (trafficLightListener != null) trafficLightListener.onMaximizeClick();
        }), greenLp);

        rowContent.addView(trafficLightsRow, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        titleContainer = new LinearLayout(context);
        titleContainer.setOrientation(HORIZONTAL);
        titleContainer.setGravity(Gravity.CENTER_VERTICAL);

        titleView = new TextView(context);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        MacOSTheme.Fonts.applySerif(titleView, MacOSTheme.Fonts.TOOLBAR_TITLE_SP, true, MacOSTheme.Colors.TEXT_PRIMARY);
        titleContainer.addView(titleView, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        subtitleView = new TextView(context);
        subtitleView.setMaxLines(1);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setVisibility(GONE);
        MacOSTheme.Fonts.applyMono(subtitleView, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_SECONDARY);
        LayoutParams subLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subLp.leftMargin = MacOSTheme.dpInt(context, 6);
        titleContainer.addView(subtitleView, subLp);

        LayoutParams titleContainerLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleContainerLp.leftMargin = MacOSTheme.dpInt(context, 12);
        titleContainerLp.rightMargin = MacOSTheme.dpInt(context, 12);
        rowContent.addView(titleContainer, titleContainerLp);

        rightSlot = new LinearLayout(context);
        rightSlot.setOrientation(HORIZONTAL);
        rightSlot.setGravity(Gravity.CENTER_VERTICAL);
        rowContent.addView(rightSlot, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        applyLayoutMode();
    }

    private View createDot(int color, Runnable onClick) {
        View dot = new View(getContext());
        dot.setBackground(MacOSTheme.roundedRect(
                getContext(),
                color,
                MacOSTheme.Radii.PILL_DP,
                MacOSTheme.Colors.TRANSPARENT,
                0f
        ));
        dot.setClickable(true);
        dot.setFocusable(true);
        dot.setOnHoverListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_HOVER_ENTER) {
                v.setAlpha(0.80f);
            } else if (event.getAction() == MotionEvent.ACTION_HOVER_EXIT) {
                v.setAlpha(1.0f);
            }
            return false;
        });
        dot.setOnClickListener(v -> onClick.run());
        return dot;
    }

    public void setTitle(String title) {
        titleView.setText(title != null ? title : "");
    }

    public void setSubtitle(String subtitle) {
        if (subtitle != null && !subtitle.isEmpty() && !compactMode) {
            subtitleView.setText(subtitle);
            subtitleView.setVisibility(VISIBLE);
        } else {
            subtitleView.setText("");
            subtitleView.setVisibility(GONE);
        }
    }

    public void setShowTrafficLights(boolean show) {
        this.showTrafficLights = show;
        applyLayoutMode();
    }

    public void setCompactMode(boolean compact) {
        this.compactMode = compact;
        applyLayoutMode();
    }

    public void setTrafficLightListener(TrafficLightListener listener) {
        this.trafficLightListener = listener;
    }

    public LinearLayout getRightSlot() {
        return rightSlot;
    }

    public void addRightView(View view) {
        if (view != null) {
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (rightSlot.getChildCount() > 0) {
                lp.leftMargin = MacOSTheme.dpInt(getContext(), compactMode ? 4 : 8);
            }
            rightSlot.addView(view, lp);
        }
    }

    private void applyLayoutMode() {
        int padH = MacOSTheme.dpInt(getContext(), compactMode ? MacOSTheme.Spacing.MD_DP : MacOSTheme.Spacing.LG_DP);
        rowContent.setPadding(padH, 0, padH, 0);
        trafficLightsRow.setVisibility(showTrafficLights ? VISIBLE : GONE);

        boolean centered = showTrafficLights && !compactMode;
        titleContainer.setGravity(centered ? Gravity.CENTER : (Gravity.START | Gravity.CENTER_VERTICAL));

        if (compactMode || subtitleView.getText().length() == 0) {
            subtitleView.setVisibility(GONE);
        } else {
            subtitleView.setVisibility(VISIBLE);
        }
    }
}
