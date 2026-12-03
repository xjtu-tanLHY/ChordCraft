package com.chordcraft.android.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.chordcraft.android.ui.theme.MacOSTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * macOS Frosted Glass fixed 240dp sidebar with vibrancy surface (0xCC1C1C1E),
 * 1dp right divider, 12dp padding, section headers, 44dp nav rows, and optional footer slot.
 */
public class VibrancySidebarView extends LinearLayout {

    public static final class NavItem {
        public final String id;
        public final String label;
        public final String icon;
        public final String badge;
        public final String section;

        public NavItem(String id, String label, String icon, String badge, String section) {
            this.id = id != null ? id : "";
            this.label = label != null ? label : "";
            this.icon = icon;
            this.badge = badge;
            this.section = section;
        }
    }

    public interface OnSelectListener {
        void onSelect(String id);
    }

    private final LinearLayout contentColumn;
    private final TextView sectionTitleView;
    private final LinearLayout navListColumn;
    private final LinearLayout footerContainer;
    private final FrameLayout footerSlot;

    private final List<NavItem> items = new ArrayList<>();
    private final List<SidebarNavRow> rowViews = new ArrayList<>();
    private String selectedId = "";
    private OnSelectListener onSelectListener;

    public VibrancySidebarView(Context context) {
        this(context, null);
    }

    public VibrancySidebarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public VibrancySidebarView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setBackgroundColor(MacOSTheme.Colors.VIBRANCY_BG);

        int pad = MacOSTheme.dpInt(context, MacOSTheme.Spacing.SIDEBAR_PADDING_DP);

        contentColumn = new LinearLayout(context);
        contentColumn.setOrientation(VERTICAL);
        contentColumn.setPadding(pad, pad, pad, pad);
        addView(contentColumn, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));

        // 1dp right border divider
        View rightDivider = new View(context);
        rightDivider.setBackgroundColor(MacOSTheme.Colors.BORDER_DEFAULT);
        addView(rightDivider, new LayoutParams(
                Math.max(1, MacOSTheme.dpInt(context, MacOSTheme.Spacing.BORDER_WIDTH_DP)),
                LayoutParams.MATCH_PARENT
        ));

        sectionTitleView = new TextView(context);
        sectionTitleView.setVisibility(GONE);
        sectionTitleView.setLetterSpacing(0.06f);
        MacOSTheme.Fonts.applySans(sectionTitleView, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_DISABLED);
        int rowPadH = MacOSTheme.dpInt(context, MacOSTheme.Spacing.ROW_PADDING_H_DP);
        sectionTitleView.setPadding(
                rowPadH,
                MacOSTheme.dpInt(context, 4),
                rowPadH,
                MacOSTheme.dpInt(context, 8)
        );
        contentColumn.addView(sectionTitleView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);
        navListColumn = new LinearLayout(context);
        navListColumn.setOrientation(VERTICAL);
        scrollView.addView(navListColumn, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        contentColumn.addView(scrollView, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        footerContainer = new LinearLayout(context);
        footerContainer.setOrientation(VERTICAL);
        footerContainer.setVisibility(GONE);

        View footerDivider = new View(context);
        footerDivider.setBackgroundColor(MacOSTheme.Colors.DIVIDER);
        LayoutParams divLp = new LayoutParams(
                LayoutParams.MATCH_PARENT,
                Math.max(1, MacOSTheme.dpInt(context, MacOSTheme.Spacing.BORDER_WIDTH_DP))
        );
        divLp.topMargin = MacOSTheme.dpInt(context, MacOSTheme.Spacing.SM_DP);
        divLp.bottomMargin = MacOSTheme.dpInt(context, MacOSTheme.Spacing.MD_DP);
        footerContainer.addView(footerDivider, divLp);

        footerSlot = new FrameLayout(context);
        footerContainer.addView(footerSlot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        contentColumn.addView(footerContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setSectionTitle(String title) {
        if (title != null && !title.isEmpty()) {
            sectionTitleView.setText(title);
            sectionTitleView.setVisibility(VISIBLE);
        } else {
            sectionTitleView.setText("");
            sectionTitleView.setVisibility(GONE);
        }
    }

    public void setItems(List<NavItem> navItems) {
        items.clear();
        if (navItems != null) {
            items.addAll(navItems);
        }
        rebuildList();
    }

    public void setSelectedId(String id) {
        this.selectedId = id != null ? id : "";
        for (SidebarNavRow row : rowViews) {
            row.setSelectedState(this.selectedId.equals(row.item.id), true);
        }
    }

    public void setOnSelectListener(OnSelectListener listener) {
        this.onSelectListener = listener;
    }

    public void setFooterView(View view) {
        footerSlot.removeAllViews();
        if (view != null) {
            footerSlot.addView(view);
            footerContainer.setVisibility(VISIBLE);
        } else {
            footerContainer.setVisibility(GONE);
        }
    }

    private void rebuildList() {
        navListColumn.removeAllViews();
        rowViews.clear();
        int rowPadH = MacOSTheme.dpInt(getContext(), MacOSTheme.Spacing.ROW_PADDING_H_DP);
        int rowGap = MacOSTheme.dpInt(getContext(), 2);

        for (int i = 0; i < items.size(); i++) {
            NavItem item = items.get(i);
            boolean showHeader = item.section != null && !item.section.isEmpty()
                    && (i == 0 || !item.section.equals(items.get(i - 1).section));
            if (showHeader) {
                TextView header = new TextView(getContext());
                header.setText(item.section);
                MacOSTheme.Fonts.applySans(header, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_DISABLED);
                header.setPadding(
                        rowPadH,
                        MacOSTheme.dpInt(getContext(), i == 0 ? 4 : 12),
                        rowPadH,
                        MacOSTheme.dpInt(getContext(), 4)
                );
                navListColumn.addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            }

            SidebarNavRow row = new SidebarNavRow(getContext(), item);
            row.setSelectedState(selectedId.equals(item.id), false);
            row.setOnClickListener(v -> {
                setSelectedId(item.id);
                if (onSelectListener != null) {
                    onSelectListener.onSelect(item.id);
                }
            });
            LayoutParams rowLp = new LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    MacOSTheme.dpInt(getContext(), MacOSTheme.Spacing.ROW_HEIGHT_DP)
            );
            if (i > 0) {
                rowLp.topMargin = rowGap;
            }
            navListColumn.addView(row, rowLp);
            rowViews.add(row);
        }
    }

    private static final class SidebarNavRow extends LinearLayout {
        final NavItem item;
        private final TextView iconView;
        private final TextView labelView;
        private final TextView badgeView;
        private final GradientDrawable bgDrawable;
        private boolean selected = false;
        private boolean hovered = false;
        private boolean pressed = false;
        private int currentBg = MacOSTheme.Colors.TRANSPARENT;
        private ValueAnimator bgAnimator;

        SidebarNavRow(Context context, NavItem item) {
            super(context);
            this.item = item;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setClickable(true);
            setFocusable(true);

            int padH = MacOSTheme.dpInt(context, MacOSTheme.Spacing.ROW_PADDING_H_DP);
            setPadding(padH, 0, padH, 0);

            bgDrawable = MacOSTheme.roundedRect(
                    context,
                    currentBg,
                    MacOSTheme.Radii.ROW_DP,
                    MacOSTheme.Colors.TRANSPARENT,
                    0f
            );
            setBackground(bgDrawable);

            iconView = new TextView(context);
            iconView.setGravity(Gravity.CENTER);
            MacOSTheme.Fonts.applySans(iconView, MacOSTheme.Fonts.BODY_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
            if (item.icon != null && !item.icon.isEmpty()) {
                iconView.setText(item.icon);
                LayoutParams iconLp = new LayoutParams(MacOSTheme.dpInt(context, 20), LayoutParams.WRAP_CONTENT);
                iconLp.rightMargin = MacOSTheme.dpInt(context, 10);
                addView(iconView, iconLp);
            } else {
                iconView.setVisibility(GONE);
            }

            labelView = new TextView(context);
            labelView.setText(item.label);
            labelView.setMaxLines(1);
            labelView.setEllipsize(TextUtils.TruncateAt.END);
            MacOSTheme.Fonts.applySans(labelView, MacOSTheme.Fonts.CONTROL_SP, false, MacOSTheme.Colors.TEXT_SECONDARY);
            addView(labelView, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            badgeView = new TextView(context);
            MacOSTheme.Fonts.applyMono(badgeView, MacOSTheme.Fonts.CAPTION_SP, true, MacOSTheme.Colors.TEXT_SECONDARY);
            badgeView.setBackground(MacOSTheme.roundedRect(
                    context,
                    MacOSTheme.Colors.HOVER_WHITE_6,
                    MacOSTheme.Radii.PILL_DP,
                    MacOSTheme.Colors.TRANSPARENT,
                    0f
            ));
            badgeView.setPadding(
                    MacOSTheme.dpInt(context, 6),
                    MacOSTheme.dpInt(context, 2),
                    MacOSTheme.dpInt(context, 6),
                    MacOSTheme.dpInt(context, 2)
            );
            if (item.badge != null && !item.badge.isEmpty()) {
                badgeView.setText(item.badge);
                LayoutParams badgeLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                badgeLp.leftMargin = MacOSTheme.dpInt(context, 8);
                addView(badgeView, badgeLp);
            } else {
                badgeView.setVisibility(GONE);
            }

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

            setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    pressed = true;
                    updateVisuals(true);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    pressed = false;
                    updateVisuals(true);
                }
                return false;
            });
        }

        void setSelectedState(boolean selected, boolean animate) {
            this.selected = selected;
            updateVisuals(animate);
        }

        private void updateVisuals(boolean animate) {
            int targetBg = selected
                    ? MacOSTheme.Colors.SELECTION_BLUE_FILL
                    : (pressed ? MacOSTheme.Colors.PRESSED_WHITE_12
                    : (hovered ? MacOSTheme.Colors.HOVER_WHITE_8 : MacOSTheme.Colors.TRANSPARENT));

            iconView.setTextColor(selected ? MacOSTheme.Colors.SYSTEM_BLUE : MacOSTheme.Colors.TEXT_SECONDARY);
            labelView.setTextColor(selected ? MacOSTheme.Colors.TEXT_PRIMARY : MacOSTheme.Colors.TEXT_SECONDARY);
            labelView.setTypeface(MacOSTheme.Fonts.SANS, selected ? Typeface.BOLD : Typeface.NORMAL);
            badgeView.setTextColor(selected ? MacOSTheme.Colors.SYSTEM_BLUE : MacOSTheme.Colors.TEXT_SECONDARY);

            if (bgAnimator != null) bgAnimator.cancel();
            if (!animate) {
                currentBg = targetBg;
                bgDrawable.setColor(targetBg);
                return;
            }
            bgAnimator = MacOSTheme.Motion.animateColor(currentBg, targetBg, c -> {
                currentBg = c;
                bgDrawable.setColor(c);
            });
        }
    }
}
