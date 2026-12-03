package com.chordcraft.android.canvas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.Iterator;
import java.util.List;

import app.tuxguitar.graphics.control.TGBeatImpl;
import app.tuxguitar.graphics.control.TGController;
import app.tuxguitar.graphics.control.TGFactoryImpl;
import app.tuxguitar.graphics.control.TGLayout;
import app.tuxguitar.graphics.control.TGLayoutHorizontal;
import app.tuxguitar.graphics.control.TGLayoutStyles;
import app.tuxguitar.graphics.control.TGLayoutVertical;
import app.tuxguitar.graphics.control.TGMeasureImpl;
import app.tuxguitar.graphics.control.TGResourceBuffer;
import app.tuxguitar.graphics.control.TGTrackImpl;
import app.tuxguitar.graphics.control.TGTrackSpacing;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.resource.UIRectangle;
import app.tuxguitar.ui.resource.UIResourceFactory;

/**
 * Custom Android {@link View} implementing {@link TGController} to render
 * TuxGuitar notation and tablature in macOS Frosted Glass Dark styling.
 *
 * <p>Supports vertical/horizontal layout modes, configurable {@link TGLayout}
 * display flags, touch tap hit-testing, {@link ScaleGestureDetector} pinch
 * zoom, pan scrolling, playback beat highlighting with auto-scroll, and
 * EN / zh-CN overlay strings.</p>
 */
public class ScoreCanvasView extends View implements TGController {

    public interface OnScoreTapListener {
        void onBeatSelected(int trackNumber, int measureNumber, long beatStart, int stringNumber, boolean isLongPress);
    }

    public interface OnZoomChangedListener {
        void onZoomChanged(float zoomRatio);
    }

    public static final String LANG_EN = "en";
    public static final String LANG_ZH_CN = "zh-CN";

    private static final int DEFAULT_LAYOUT_STYLE =
            TGLayout.DISPLAY_TABLATURE
            | TGLayout.DISPLAY_SCORE
            | TGLayout.DISPLAY_COMPACT
            | TGLayout.HIGHLIGHT_PLAYED_BEAT;

    private final AndroidResourceFactory resourceFactory;
    private final TGResourceBuffer resourceBuffer;
    private final DarkScoreStyles styles;

    private TGSongManager songManager;
    private TGSong song;
    private TGLayout layout;
    private int layoutMode = TGLayout.MODE_VERTICAL;
    private int layoutStyle = DEFAULT_LAYOUT_STYLE;

    private float density = 1f;
    private float zoomRatio = 1f;
    private float minZoomRatio = 0.35f;
    private float maxZoomRatio = 2.5f;
    private float scalePreviewRatio = 0f;
    private float scalePivotX = 0f;
    private float scalePivotY = 0f;
    /** When >= 0 the pending zoom change keeps this view point pinned instead of the origin. */
    private float pendingFocusX = -1f;
    private float pendingFocusY = -1f;

    private float scrollX = 0f;
    private float scrollY = 0f;
    private float maxScrollX = 0f;
    private float maxScrollY = 0f;

    private int selectedTrackNumber = 1;
    private int selectedMeasureNumber = 1;
    private long selectedBeatStart = 0L;
    private int selectedStringNumber = 1;

    private boolean playing = false;
    private int playingMeasureNumber = -1;
    private int playingBeatIndex = -1;
    private int loopStartMeasure = -1;
    private int loopEndMeasure = -1;
    private boolean autoScrollEnabled = true;

    private String language = LANG_EN;
    private boolean showZoomPill = true;

    private OnScoreTapListener onScoreTapListener;
    private OnZoomChangedListener onZoomChangedListener;

    private GestureDetector gestureDetector;
    private ScaleGestureDetector scaleGestureDetector;

    private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tempRect = new RectF();
    private final RectF zoomPillRect = new RectF();

    public ScoreCanvasView(Context context) {
        this(context, null, 0);
    }

    public ScoreCanvasView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ScoreCanvasView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        this.resourceFactory = new AndroidResourceFactory();
        this.resourceBuffer = new TGResourceBuffer();
        this.styles = new DarkScoreStyles();
        this.songManager = new TGSongManager(new TGFactoryImpl());
        if (context != null && context.getResources() != null && context.getResources().getDisplayMetrics() != null) {
            this.density = Math.max(1f, context.getResources().getDisplayMetrics().density);
        }
        initDetectors(context);
        rebuildLayout();
    }

    private void initDetectors(Context context) {
        if (context == null) {
            return;
        }
        this.scaleGestureDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float startZoom = 1f;

            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                startZoom = zoomRatio;
                scalePivotX = detector.getFocusX();
                scalePivotY = detector.getFocusY();
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                // Track the live focus: the fingers usually drift while pinching.
                scalePivotX = detector.getFocusX();
                scalePivotY = detector.getFocusY();
                float next = clamp(startZoom * detector.getScaleFactor(), minZoomRatio, maxZoomRatio);
                scalePreviewRatio = next;
                invalidate();
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector detector) {
                float target = scalePreviewRatio;
                scalePreviewRatio = 0f;
                if (target <= 0f || Math.abs(target - zoomRatio) <= 0.001f) {
                    invalidate();
                    return;
                }
                // Real relayout on the next frame; keep the point under the fingers pinned.
                pendingFocusX = scalePivotX;
                pendingFocusY = scalePivotY;
                setZoomRatio(target);
                pendingFocusX = -1f;
                pendingFocusY = -1f;
            }
        });

        this.gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (handleZoomPillTap(e.getX(), e.getY())) {
                    return true;
                }
                handleTap(e.getX(), e.getY(), false);
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                handleTap(e.getX(), e.getY(), true);
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                scrollByDelta(distanceX, distanceY);
                return true;
            }
        });
    }

    // -------------------------------------------------------------------------
    // Public Song & Playback State API
    // -------------------------------------------------------------------------

    public void setSong(TGSongManager manager, TGSong song) {
        this.songManager = (manager != null ? manager : new TGSongManager(new TGFactoryImpl()));
        this.song = song;
        this.scrollX = 0f;
        this.scrollY = 0f;
        this.selectedTrackNumber = 1;
        this.selectedMeasureNumber = 1;
        this.selectedBeatStart = 0L;
        this.selectedStringNumber = 1;
        updateTablature();
    }

    public void updateTablature() {
        if (this.layout != null && this.song != null) {
            this.layout.updateSong();
            this.resourceBuffer.disposeUnregisteredResources();
        }
        invalidate();
    }

    public void updateMeasures(List<Integer> measureNumbers) {
        if (this.layout != null && this.song != null && measureNumbers != null) {
            this.layout.updateMeasureNumbers(measureNumbers);
            this.resourceBuffer.disposeUnregisteredResources();
        }
        invalidate();
    }

    public void setPlaybackPosition(boolean playing, int measureNumber, int beatIndex) {
        boolean changed = (this.playing != playing
                || this.playingMeasureNumber != measureNumber
                || this.playingBeatIndex != beatIndex);
        this.playing = playing;
        this.playingMeasureNumber = measureNumber;
        this.playingBeatIndex = beatIndex;
        if (changed) {
            if (playing && autoScrollEnabled && measureNumber > 0) {
                scrollToMeasure(measureNumber);
            }
            postInvalidate();
        }
    }

    public void setCaretPosition(int trackNumber, int measureNumber, long beatStart, int stringNumber) {
        this.selectedTrackNumber = Math.max(1, trackNumber);
        this.selectedMeasureNumber = Math.max(1, measureNumber);
        this.selectedBeatStart = Math.max(0L, beatStart);
        this.selectedStringNumber = Math.max(1, stringNumber);
        invalidate();
    }

    public void setLoopRange(int startMeasure, int endMeasure) {
        this.loopStartMeasure = startMeasure;
        this.loopEndMeasure = endMeasure;
        invalidate();
    }

    public void setLayoutMode(int mode) {
        int normalized = (mode == TGLayout.MODE_HORIZONTAL) ? TGLayout.MODE_HORIZONTAL : TGLayout.MODE_VERTICAL;
        if (this.layoutMode != normalized) {
            this.layoutMode = normalized;
            this.scrollX = 0f;
            this.scrollY = 0f;
            rebuildLayout();
            updateTablature();
        }
    }

    public int getLayoutMode() {
        return this.layoutMode;
    }

    public void setLayoutStyleFlags(int flags) {
        if ((flags & TGLayout.DISPLAY_TABLATURE) == 0 && (flags & TGLayout.DISPLAY_SCORE) == 0) {
            flags |= TGLayout.DISPLAY_TABLATURE;
        }
        if (this.layoutStyle != flags) {
            this.layoutStyle = flags;
            rebuildLayout();
            updateTablature();
        }
    }

    public void toggleLayoutFlag(int flag) {
        setLayoutStyleFlags(this.layoutStyle ^ flag);
    }

    public int getLayoutStyleFlags() {
        return this.layoutStyle;
    }

    public void setZoomRatio(float ratio) {
        float clamped = clamp(ratio, minZoomRatio, maxZoomRatio);
        if (Math.abs(this.zoomRatio - clamped) > 0.001f) {
            float previousZoom = this.zoomRatio;
            float previousScrollX = this.scrollX;
            float previousScrollY = this.scrollY;

            this.zoomRatio = clamped;
            if (this.layout != null) {
                this.layout.loadStyles(this.density * this.zoomRatio);
            }

            // Everything is laid out again at the new scale, so the scroll offset has to be
            // moved too - otherwise the score jumps to a completely different place.
            if (this.pendingFocusX >= 0f) {
                this.scrollX = ZoomMath.scrollToKeepFocus(this.pendingFocusX, previousScrollX, previousZoom, clamped);
                this.scrollY = ZoomMath.scrollToKeepFocus(this.pendingFocusY, previousScrollY, previousZoom, clamped);
            } else {
                this.scrollX = ZoomMath.scaleScroll(previousScrollX, previousZoom, clamped);
                this.scrollY = ZoomMath.scaleScroll(previousScrollY, previousZoom, clamped);
            }
            this.scrollX = Math.max(0f, this.scrollX);
            this.scrollY = Math.max(0f, this.scrollY);

            updateTablature();
            if (this.onZoomChangedListener != null) {
                this.onZoomChangedListener.onZoomChanged(this.zoomRatio);
            }
        }
    }

    public float getZoomRatio() {
        return this.zoomRatio;
    }

    public void resetZoom() {
        setZoomRatio(1f);
    }

    public void zoomIn() {
        setZoomRatio(ZoomMath.nextStep(this.zoomRatio, true, minZoomRatio, maxZoomRatio));
    }

    public void zoomOut() {
        setZoomRatio(ZoomMath.nextStep(this.zoomRatio, false, minZoomRatio, maxZoomRatio));
    }

    public void setAutoScrollEnabled(boolean enabled) {
        this.autoScrollEnabled = enabled;
    }

    public boolean isAutoScrollEnabled() {
        return this.autoScrollEnabled;
    }

    public void setLanguage(String language) {
        String normalized = LANG_ZH_CN.equalsIgnoreCase(language) ? LANG_ZH_CN : LANG_EN;
        if (!normalized.equals(this.language)) {
            this.language = normalized;
            invalidate();
        }
    }

    public String getLanguage() {
        return this.language;
    }

    public void setShowZoomPill(boolean showZoomPill) {
        this.showZoomPill = showZoomPill;
        invalidate();
    }

    public void setOnScoreTapListener(OnScoreTapListener listener) {
        this.onScoreTapListener = listener;
    }

    public void setOnZoomChangedListener(OnZoomChangedListener listener) {
        this.onZoomChangedListener = listener;
    }

    // -------------------------------------------------------------------------
    // Localized EN / zh-CN Strings
    // -------------------------------------------------------------------------

    public String getEmptyScoreTitle() {
        return LANG_ZH_CN.equals(language) ? "未加载曲谱" : "No Score Loaded";
    }

    public String getEmptyScoreSubtitle() {
        return LANG_ZH_CN.equals(language)
                ? "请导入 Guitar Pro / MIDI 文件，或使用 AI 生成吉他谱"
                : "Import a Guitar Pro / MIDI file or generate tabs with AI";
    }

    public String getLayoutModeLabel() {
        if (layoutMode == TGLayout.MODE_HORIZONTAL) {
            return LANG_ZH_CN.equals(language) ? "横向滚谱" : "Horizontal";
        }
        return LANG_ZH_CN.equals(language) ? "纵向排版" : "Vertical";
    }

    public String getZoomResetHint() {
        return LANG_ZH_CN.equals(language) ? "点按重置" : "Tap to reset";
    }

    // -------------------------------------------------------------------------
    // Layout & Drawing
    // -------------------------------------------------------------------------

    private void rebuildLayout() {
        if (this.layout != null) {
            this.layout.disposeLayout();
        }
        if (this.layoutMode == TGLayout.MODE_HORIZONTAL) {
            this.layout = new TGLayoutHorizontal(this, this.layoutStyle);
        } else {
            this.layout = new TGLayoutVertical(this, this.layoutStyle);
        }
        this.layout.loadStyles(this.density * this.zoomRatio);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (canvas == null) {
            return;
        }

        // 1. Deep dark macOS canvas background (#1c1c1e)
        canvas.drawColor(DarkScoreStyles.COLOR_BG_HEX);

        int viewW = getWidth();
        int viewH = getHeight();
        if (viewW <= 0 || viewH <= 0) {
            return;
        }

        if (this.song == null || this.song.countTracks() == 0 || this.song.countMeasureHeaders() == 0) {
            drawEmptyState(canvas, viewW, viewH);
            return;
        }

        canvas.save();
        if (this.scalePreviewRatio > 0f) {
            float factor = this.scalePreviewRatio / Math.max(0.01f, this.zoomRatio);
            // Zoom around the pinch focus. Scaling around (0,0) made the score fly away from
            // the fingers while the gesture was still in progress.
            canvas.translate(this.scalePivotX, this.scalePivotY);
            canvas.scale(factor, factor);
            canvas.translate(-this.scalePivotX, -this.scalePivotY);
        }

        // 2. Measure bands (#2c2c2e) behind visible measures
        // Overlays live in layout coordinates, exactly like the notation itself, so they must
        // be translated by the current scroll offset or they would drift away from the score.
        canvas.save();
        canvas.translate(-this.scrollX, -this.scrollY);
        drawMeasureBands(canvas, viewW, viewH);
        canvas.restore();

        // 3. TuxGuitar notation & tablature
        AndroidPainter painter = new AndroidPainter(canvas);
        UIRectangle area = new UIRectangle(0f, 0f, viewW, viewH);
        this.layout.paint(painter, area, -this.scrollX, -this.scrollY);

        // 4. Playing beat highlight (#30d158) & active caret (#0a84ff)
        canvas.save();
        canvas.translate(-this.scrollX, -this.scrollY);
        drawPlaybackHighlight(canvas);
        drawCaret(canvas);
        canvas.restore();

        // 5. Update scroll bounds from layout dimensions
        this.maxScrollX = Math.max(0f, this.layout.getWidth() - viewW);
        this.maxScrollY = Math.max(0f, this.layout.getHeight() - viewH);
        float boundedScrollX = clamp(this.scrollX, 0f, this.maxScrollX);
        float boundedScrollY = clamp(this.scrollY, 0f, this.maxScrollY);
        boolean scrollChanged = boundedScrollX != this.scrollX || boundedScrollY != this.scrollY;
        this.scrollX = boundedScrollX;
        this.scrollY = boundedScrollY;

        painter.dispose();
        canvas.restore();

        // 6. Floating zoom pill
        if (this.showZoomPill) {
            drawZoomPill(canvas, viewW, viewH);
        }

        // Zooming out can push the viewport past the end of the score; the clamp above only
        // takes effect on the next frame, so repaint once to settle on the real bounds.
        if (scrollChanged) {
            postInvalidateOnAnimation();
        }
    }

    private void drawMeasureBands(Canvas canvas, int viewW, int viewH) {
        TGTrackImpl track = getSelectedTrackImpl();
        if (track == null) {
            return;
        }
        float pad = 4f * this.density;
        float radius = 8f * this.density;
        // The canvas is already translated by (-scrollX, -scrollY) here, so the visible
        // window in these coordinates starts at (scrollX, scrollY) instead of (0, 0).
        float visibleLeft = this.scrollX;
        float visibleTop = this.scrollY;
        float visibleRight = visibleLeft + viewW;
        float visibleBottom = visibleTop + viewH;
        Iterator<TGMeasure> it = track.getMeasures();
        while (it.hasNext()) {
            TGMeasureImpl measure = (TGMeasureImpl) it.next();
            if (measure.isOutOfBounds() || measure.getTs() == null) {
                continue;
            }
            float x = measure.getPosX();
            float y = measure.getPosY();
            float w = measure.getWidth(this.layout) + measure.getSpacing();
            float h = measure.getTs().getSize();
            if (x + w < visibleLeft || x > visibleRight || y + h < visibleTop || y > visibleBottom) {
                continue;
            }
            this.tempRect.set(x - pad, y - pad, x + w + pad, y + h + pad);
            this.overlayPaint.setStyle(Paint.Style.FILL);
            this.overlayPaint.setColor(isRunning(measure)
                    ? DarkScoreStyles.COLOR_PLAY_GREEN_FILL_HEX
                    : DarkScoreStyles.COLOR_MEASURE_BAND_HEX);
            canvas.drawRoundRect(this.tempRect, radius, radius, this.overlayPaint);

            this.overlayPaint.setStyle(Paint.Style.STROKE);
            this.overlayPaint.setStrokeWidth(Math.max(1f, this.density));
            this.overlayPaint.setColor(isRunning(measure)
                    ? DarkScoreStyles.COLOR_PLAY_GREEN_HEX
                    : DarkScoreStyles.COLOR_MEASURE_BORDER_HEX);
            canvas.drawRoundRect(this.tempRect, radius, radius, this.overlayPaint);
        }
    }

    private void drawPlaybackHighlight(Canvas canvas) {
        if (!this.playing || this.playingMeasureNumber <= 0) {
            return;
        }
        TGTrackImpl track = getSelectedTrackImpl();
        if (track == null || this.playingMeasureNumber > track.countMeasures()) {
            return;
        }
        TGMeasureImpl measure = (TGMeasureImpl) track.getMeasure(this.playingMeasureNumber - 1);
        if (measure == null || measure.isOutOfBounds() || measure.getTs() == null) {
            return;
        }
        List<TGBeat> beats = measure.getBeats();
        if (beats == null || beats.isEmpty()) {
            return;
        }
        int idx = Math.max(0, Math.min(this.playingBeatIndex, beats.size() - 1));
        TGBeatImpl beat = (TGBeatImpl) beats.get(idx);
        float leftSpacing = measure.getHeaderImpl().getLeftSpacing(this.layout);
        float beatX = measure.getPosX() + leftSpacing + beat.getPosX() + beat.getSpacing(this.layout);
        float beatW = Math.max(12f * this.density, this.layout.getStringSpacing() * 1.4f);
        float top = measure.getPosY();
        float bottom = top + measure.getTs().getSize();

        this.tempRect.set(beatX - beatW * 0.35f, top, beatX + beatW * 0.65f, bottom);
        this.overlayPaint.setStyle(Paint.Style.FILL);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_PLAY_GREEN_FILL_HEX);
        canvas.drawRoundRect(this.tempRect, 4f * this.density, 4f * this.density, this.overlayPaint);

        this.overlayPaint.setStyle(Paint.Style.STROKE);
        this.overlayPaint.setStrokeWidth(1.5f * this.density);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_PLAY_GREEN_HEX);
        canvas.drawLine(beatX, top, beatX, bottom, this.overlayPaint);
    }

    private void drawCaret(Canvas canvas) {
        if (this.playing) {
            return;
        }
        TGTrackImpl track = getSelectedTrackImpl();
        if (track == null || this.selectedMeasureNumber < 1 || this.selectedMeasureNumber > track.countMeasures()) {
            return;
        }
        TGMeasureImpl measure = (TGMeasureImpl) track.getMeasure(this.selectedMeasureNumber - 1);
        if (measure == null || measure.isOutOfBounds() || measure.getTs() == null) {
            return;
        }
        TGBeatImpl beat = findBeatByStart(measure, this.selectedBeatStart);
        if (beat == null) {
            return;
        }
        float stringSpacing = this.layout.getStringSpacing();
        float leftSpacing = measure.getHeaderImpl().getLeftSpacing(this.layout);
        float x = measure.getPosX() + leftSpacing + beat.getPosX() + beat.getSpacing(this.layout);
        float size = Math.max(10f * this.density, (stringSpacing - 2f * this.layout.getScale()) * 1.8f);
        float tabTop = measure.getPosY() + measure.getTs().getPosition(TGTrackSpacing.POSITION_TABLATURE);
        float y = tabTop + ((this.selectedStringNumber - 1) * stringSpacing);

        this.tempRect.set(x - size * 0.4f, y - size * 0.5f, x + size * 0.6f, y + size * 0.5f);
        this.overlayPaint.setStyle(Paint.Style.FILL);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_CARET_BLUE_FILL_HEX);
        canvas.drawRoundRect(this.tempRect, 4f * this.density, 4f * this.density, this.overlayPaint);

        this.overlayPaint.setStyle(Paint.Style.STROKE);
        this.overlayPaint.setStrokeWidth(1.5f * this.density);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_CARET_BLUE_HEX);
        canvas.drawRoundRect(this.tempRect, 4f * this.density, 4f * this.density, this.overlayPaint);
    }

    private void drawEmptyState(Canvas canvas, int viewW, int viewH) {
        float cx = viewW / 2f;
        float cy = viewH / 2f;

        this.overlayPaint.setStyle(Paint.Style.FILL);
        this.overlayPaint.setTextAlign(Paint.Align.CENTER);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_NOTATION_HEX);
        this.overlayPaint.setTextSize(16f * this.density);
        canvas.drawText(getEmptyScoreTitle(), cx, cy - 8f * this.density, this.overlayPaint);

        this.overlayPaint.setColor(DarkScoreStyles.COLOR_SECONDARY_TEXT_HEX);
        this.overlayPaint.setTextSize(12.5f * this.density);
        canvas.drawText(getEmptyScoreSubtitle(), cx, cy + 16f * this.density, this.overlayPaint);
        this.overlayPaint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawZoomPill(Canvas canvas, int viewW, int viewH) {
        float displayZoom = this.scalePreviewRatio > 0f ? this.scalePreviewRatio : this.zoomRatio;
        String label = Math.round(displayZoom * 100f) + "%  ·  " + getLayoutModeLabel();
        float padH = 12f * this.density;
        float pillH = 28f * this.density;
        this.overlayPaint.setTextSize(11.5f * this.density);
        float textW = this.overlayPaint.measureText(label);
        float pillW = textW + padH * 2f;
        float margin = 14f * this.density;
        float left = viewW - pillW - margin;
        float top = viewH - pillH - margin;

        this.tempRect.set(left, top, left + pillW, top + pillH);
        this.zoomPillRect.set(this.tempRect);
        this.overlayPaint.setStyle(Paint.Style.FILL);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_PILL_BG_HEX);
        canvas.drawRoundRect(this.tempRect, pillH / 2f, pillH / 2f, this.overlayPaint);

        this.overlayPaint.setStyle(Paint.Style.STROKE);
        this.overlayPaint.setStrokeWidth(Math.max(1f, this.density));
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_PILL_BORDER_HEX);
        canvas.drawRoundRect(this.tempRect, pillH / 2f, pillH / 2f, this.overlayPaint);

        this.overlayPaint.setStyle(Paint.Style.FILL);
        this.overlayPaint.setColor(DarkScoreStyles.COLOR_NOTATION_HEX);
        float textY = top + (pillH / 2f) + (4f * this.density);
        canvas.drawText(label, left + padH, textY, this.overlayPaint);
    }

    // -------------------------------------------------------------------------
    // Touch, Hit-Test & Scrolling
    // -------------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = false;
        if (this.scaleGestureDetector != null) {
            handled = this.scaleGestureDetector.onTouchEvent(event);
        }
        if (this.gestureDetector != null && (this.scaleGestureDetector == null || !this.scaleGestureDetector.isInProgress())) {
            handled = this.gestureDetector.onTouchEvent(event) || handled;
        }
        return handled || super.onTouchEvent(event);
    }

    private boolean handleZoomPillTap(float x, float y) {
        if (!this.showZoomPill || this.zoomPillRect.isEmpty()) {
            return false;
        }
        // Hit-test the pill exactly where it was last drawn (its width depends on the label).
        if (this.zoomPillRect.contains(x, y)) {
            resetZoom();
            return true;
        }
        return false;
    }

    private void handleTap(float viewX, float viewY, boolean isLongPress) {
        if (this.song == null || this.layout == null) {
            return;
        }
        // Convert touch coordinates (view space) into layout space, otherwise taps land on the
        // wrong track/measure/beat as soon as the score has been scrolled or zoomed.
        float tapX = viewX + this.scrollX;
        float tapY = viewY + this.scrollY;
        int trackNum = this.layout.getTrackNumberAt(tapY);
        TGTrackImpl track = trackNum > 0
                ? (TGTrackImpl) this.songManager.getTrack(this.song, trackNum)
                : getSelectedTrackImpl();
        if (track == null) {
            return;
        }

        TGMeasureImpl measure = findMeasureAt(track, tapX, tapY);
        if (measure == null) {
            return;
        }

        TGBeatImpl beat = findBeatAt(measure, tapX);
        if (beat == null) {
            return;
        }

        TGString string = findStringAt(measure, tapY);
        int stringNum = (string != null ? string.getNumber() : this.selectedStringNumber);

        this.selectedTrackNumber = track.getNumber();
        this.selectedMeasureNumber = measure.getNumber();
        this.selectedBeatStart = beat.getStart();
        this.selectedStringNumber = stringNum;
        invalidate();

        if (this.onScoreTapListener != null) {
            this.onScoreTapListener.onBeatSelected(
                    this.selectedTrackNumber,
                    this.selectedMeasureNumber,
                    this.selectedBeatStart,
                    this.selectedStringNumber,
                    isLongPress
            );
        }
    }

    private TGMeasureImpl findMeasureAt(TGTrackImpl track, float x, float y) {
        TGMeasureImpl best = null;
        float bestDistY = Float.MAX_VALUE;
        Iterator<TGMeasure> it = track.getMeasures();
        while (it.hasNext()) {
            TGMeasureImpl m = (TGMeasureImpl) it.next();
            if (!m.isOutOfBounds() && m.getTs() != null) {
                float mx = m.getPosX();
                float mw = m.getWidth(this.layout) + m.getSpacing();
                if (x >= mx && x <= mx + mw) {
                    float my = m.getPosY();
                    float mh = m.getTs().getSize();
                    float distY = Math.min(Math.abs(y - my), Math.abs(y - (my + mh)));
                    if (y >= my && y <= my + mh) {
                        return m;
                    }
                    if (distY < bestDistY) {
                        bestDistY = distY;
                        best = m;
                    }
                }
            }
        }
        return best;
    }

    private TGBeatImpl findBeatAt(TGMeasureImpl measure, float x) {
        float posX = measure.getHeaderImpl().getLeftSpacing(this.layout) + measure.getPosX();
        TGBeatImpl best = null;
        float bestDiff = Float.MAX_VALUE;
        for (TGBeat b : measure.getBeats()) {
            TGBeatImpl beat = (TGBeatImpl) b;
            float diff = Math.abs(x - (posX + beat.getPosX() + beat.getSpacing(this.layout)));
            if (diff < bestDiff) {
                bestDiff = diff;
                best = beat;
            }
        }
        return best;
    }

    private TGBeatImpl findBeatByStart(TGMeasureImpl measure, long start) {
        TGBeatImpl first = null;
        for (TGBeat b : measure.getBeats()) {
            TGBeatImpl beat = (TGBeatImpl) b;
            if (first == null) {
                first = beat;
            }
            if (beat.getStart() == start) {
                return beat;
            }
        }
        return first;
    }

    private TGString findStringAt(TGMeasureImpl measure, float y) {
        float stringSpacing = this.layout.getStringSpacing();
        float firstStringY = measure.getPosY() + measure.getTs().getPosition(TGTrackSpacing.POSITION_TABLATURE);
        TGString best = null;
        float bestDist = Float.MAX_VALUE;
        for (TGString s : measure.getTrack().getStrings()) {
            float sy = firstStringY + ((s.getNumber() - 1) * stringSpacing);
            float dist = Math.abs(y - sy);
            if (dist < bestDist) {
                bestDist = dist;
                best = s;
            }
        }
        return best;
    }

    public void scrollByDelta(float dx, float dy) {
        this.scrollX = clamp(this.scrollX + dx, 0f, this.maxScrollX);
        this.scrollY = clamp(this.scrollY + dy, 0f, this.maxScrollY);
        invalidate();
    }

    public void scrollToMeasure(int measureNumber) {
        TGTrackImpl track = getSelectedTrackImpl();
        if (track == null || measureNumber < 1 || measureNumber > track.countMeasures() || this.layout == null) {
            return;
        }
        TGMeasureImpl measure = (TGMeasureImpl) track.getMeasure(measureNumber - 1);
        if (measure == null || measure.getTs() == null) {
            return;
        }
        int viewW = getWidth();
        int viewH = getHeight();
        float mX = measure.getPosX();
        float mY = measure.getPosY();
        float mW = measure.getWidth(this.layout);
        float mH = measure.getTs().getSize();
        float marginX = this.layout.getFirstMeasureSpacing();
        float marginY = this.layout.getFirstTrackSpacing();

        boolean moved = false;
        if (mX < 0f || (mX + mW > viewW && (viewW >= mW + marginX || mX > marginX))) {
            this.scrollX = clamp(this.scrollX + mX - marginX, 0f, this.maxScrollX);
            moved = true;
        }
        if (mY < 0f || (mY + mH > viewH && (viewH >= mH + marginY || mY > marginY))) {
            this.scrollY = clamp(this.scrollY + mY - marginY, 0f, this.maxScrollY);
            moved = true;
        }
        if (moved) {
            postInvalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // onDetachedFromWindow() disposes the layout and its cached resources; when this view is
        // re-attached (the editor pane is swapped in/out of the workspace host) it has to be
        // rebuilt, otherwise the score would stay blank.
        if (this.song != null) {
            rebuildLayout();
            updateTablature();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (this.layout != null) {
            this.layout.disposeLayout();
        }
        this.resourceBuffer.disposeAllResources();
    }

    // -------------------------------------------------------------------------
    // TGController Implementation
    // -------------------------------------------------------------------------

    @Override
    public UIResourceFactory getResourceFactory() {
        return this.resourceFactory;
    }

    @Override
    public TGResourceBuffer getResourceBuffer() {
        return this.resourceBuffer;
    }

    @Override
    public TGSongManager getSongManager() {
        return this.songManager;
    }

    @Override
    public TGSong getSong() {
        return this.song;
    }

    @Override
    public TGLayoutStyles getStyles() {
        return this.styles;
    }

    @Override
    public int getTrackSelection() {
        if (this.layout != null && (this.layout.getStyle() & TGLayout.DISPLAY_MULTITRACK) == 0) {
            return this.selectedTrackNumber;
        }
        return -1;
    }

    @Override
    public boolean isRunning(TGBeat beat) {
        if (!this.playing || beat == null || beat.getMeasure() == null) {
            return false;
        }
        if (!isRunning(beat.getMeasure())) {
            return false;
        }
        List<TGBeat> beats = beat.getMeasure().getBeats();
        return this.playingBeatIndex >= 0
                && this.playingBeatIndex < beats.size()
                && beats.get(this.playingBeatIndex) == beat;
    }

    @Override
    public boolean isRunning(TGMeasure measure) {
        return this.playing
                && measure != null
                && measure.getTrack() != null
                && measure.getTrack().getNumber() == this.selectedTrackNumber
                && measure.getNumber() == this.playingMeasureNumber;
    }

    @Override
    public boolean isLoopSHeader(TGMeasureHeader measureHeader) {
        return this.loopStartMeasure > 0
                && measureHeader != null
                && measureHeader.getNumber() == this.loopStartMeasure;
    }

    @Override
    public boolean isLoopEHeader(TGMeasureHeader measureHeader) {
        return this.loopEndMeasure > 0
                && measureHeader != null
                && measureHeader.getNumber() == this.loopEndMeasure;
    }

    private TGTrackImpl getSelectedTrackImpl() {
        if (this.song == null || this.songManager == null) {
            return null;
        }
        TGTrack track = this.songManager.getTrack(this.song, this.selectedTrackNumber);
        if (track == null) {
            track = this.songManager.getFirstTrack(this.song);
        }
        return (track instanceof TGTrackImpl) ? (TGTrackImpl) track : null;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
