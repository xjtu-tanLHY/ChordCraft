package com.chordcraft.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.chordcraft.android.canvas.ZoomMath;

import org.junit.Test;

/**
 * Pinch-zoom keeps the point under the fingers pinned. The canvas draws with
 * {@code translate(-scroll)}, so a layout point L appears at {@code L - scroll};
 * after a zoom the layout is scaled by {@code k = newZoom / oldZoom}.
 */
public class ZoomMathTest {

    private static final float EPS = 0.01f;

    @Test
    public void keepsFocusPointPinnedWhileZoomingIn() {
        float focus = 500f;
        float scrollBefore = 120f;
        float layoutPointBefore = focus + scrollBefore;

        float scrollAfter = ZoomMath.scrollToKeepFocus(focus, scrollBefore, 1f, 2f);
        float layoutPointAfter = layoutPointBefore * 2f;

        assertEquals("layout point stays under the finger",
                focus, layoutPointAfter - scrollAfter, EPS);
    }

    @Test
    public void keepsFocusPointPinnedWhileZoomingOut() {
        float focus = 300f;
        float scrollBefore = 800f;
        float layoutPointBefore = focus + scrollBefore;

        float scrollAfter = ZoomMath.scrollToKeepFocus(focus, scrollBefore, 2f, 0.5f);
        float layoutPointAfter = layoutPointBefore * 0.25f;

        assertEquals(focus, layoutPointAfter - scrollAfter, EPS);
    }

    @Test
    public void zoomingAtOriginJustScalesScroll() {
        float scrollBefore = 400f;
        // focus at (0,0) means the top-left corner is pinned -> scroll scales linearly
        assertEquals(800f, ZoomMath.scrollToKeepFocus(0f, scrollBefore, 1f, 2f), EPS);
    }

    @Test
    public void scaleScrollTracksContentSize() {
        assertEquals(300f, ZoomMath.scaleScroll(600f, 2f, 1f), EPS);
        assertEquals(1200f, ZoomMath.scaleScroll(600f, 1f, 2f), EPS);
    }

    @Test
    public void invalidZoomValuesLeaveScrollUntouched() {
        assertEquals(250f, ZoomMath.scrollToKeepFocus(100f, 250f, 0f, 2f), EPS);
        assertEquals(250f, ZoomMath.scrollToKeepFocus(100f, 250f, 1f, 0f), EPS);
        assertEquals(250f, ZoomMath.scaleScroll(250f, 0f, 2f), EPS);
    }

    @Test
    public void clampRespectsBounds() {
        assertEquals(0f, ZoomMath.clamp(-12f, 0f, 900f), EPS);
        assertEquals(900f, ZoomMath.clamp(1200f, 0f, 900f), EPS);
        assertEquals(42f, ZoomMath.clamp(42f, 0f, 900f), EPS);
    }

    @Test
    public void stepIsMultiplicativeAndBounded() {
        float min = 0.35f;
        float max = 2.5f;

        assertTrue("zoom in increases", ZoomMath.nextStep(1f, true, min, max) > 1f);
        assertTrue("zoom out decreases", ZoomMath.nextStep(1f, false, min, max) < 1f);
        assertEquals(max, ZoomMath.nextStep(max, true, min, max), EPS);
        assertEquals(min, ZoomMath.nextStep(min, false, min, max), EPS);

        // a step in then out returns to (almost) the same zoom level
        float in = ZoomMath.nextStep(1f, true, min, max);
        assertEquals(1f, ZoomMath.nextStep(in, false, min, max), 0.01f);
    }
}
