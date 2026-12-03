package com.chordcraft.android.canvas;

/**
 * Pure math helpers for pinch-zoom on the score canvas.
 *
 * <p>The canvas is drawn with {@code canvas.translate(-scrollX, -scrollY)}, so a layout
 * coordinate {@code L} shows up on screen at {@code L - scrollX}. When the zoom ratio changes
 * from {@code oldZoom} to {@code newZoom}, every layout coordinate is scaled by
 * {@code k = newZoom / oldZoom} (the stylesheet is rebuilt at {@code density * zoom}).
 *
 * <p>To keep whatever is under the user's fingers pinned, we solve
 * {@code L * k - scrollAfter = focus} for the new scroll offset.
 */
public final class ZoomMath {

    private ZoomMath() {
    }

    /**
     * New scroll offset that keeps the layout point currently under {@code focusView}
     * at the same screen position after zooming.
     *
     * @param focusView    touch focus in view coordinates (px)
     * @param scrollBefore scroll offset before the zoom change (px, positive = scrolled forward)
     * @param oldZoom      zoom ratio before the change
     * @param newZoom      zoom ratio after the change
     */
    public static float scrollToKeepFocus(float focusView, float scrollBefore, float oldZoom, float newZoom) {
        if (oldZoom <= 0f || newZoom <= 0f || Float.isNaN(oldZoom) || Float.isNaN(newZoom)) {
            return scrollBefore;
        }
        float k = newZoom / oldZoom;
        if (Float.isNaN(k) || Float.isInfinite(k)) {
            return scrollBefore;
        }
        return (focusView + scrollBefore) * k - focusView;
    }

    /** Scale a scroll offset proportionally when the content grows or shrinks. */
    public static float scaleScroll(float scrollBefore, float oldZoom, float newZoom) {
        if (oldZoom <= 0f || newZoom <= 0f) {
            return scrollBefore;
        }
        float k = newZoom / oldZoom;
        if (Float.isNaN(k) || Float.isInfinite(k)) {
            return scrollBefore;
        }
        return scrollBefore * k;
    }

    public static float clamp(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    /** Multiplicative zoom step, so each tap feels equally large at any zoom level. */
    public static float nextStep(float current, boolean zoomIn, float min, float max) {
        float stepped = zoomIn ? current * 1.12f : current / 1.12f;
        return clamp(stepped, min, max);
    }
}
