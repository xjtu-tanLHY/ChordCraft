package com.chordcraft.android.canvas;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.resource.UIFont;
import app.tuxguitar.ui.resource.UIImage;
import app.tuxguitar.ui.resource.UIPainter;

/**
 * Android {@link UIPainter} implementation over {@link Canvas}, {@link Paint},
 * {@link Path}, {@link Typeface}, and {@link RectF}.
 */
public class AndroidPainter implements UIPainter {

    private Canvas canvas;
    private Paint paint;
    private Path path;
    private boolean pathEmpty;
    private int style;
    private int alpha;

    private AndroidColor foreground;
    private AndroidColor background;
    private final Rect textBounds = new Rect();
    private final RectF rectF = new RectF();

    public AndroidPainter(Canvas canvas) {
        this.canvas = canvas;
        this.paint = new Paint();
        this.paint.setAntiAlias(true);
        this.alpha = 0xff;
        this.foreground = new AndroidColor(new UIColorModel(237, 237, 238));
        this.background = new AndroidColor(new UIColorModel(28, 28, 30));
    }

    public Canvas getCanvas() {
        return this.canvas;
    }

    @Override
    public void initPath(int style) {
        this.style = style;
        this.path = new Path();
        this.pathEmpty = true;
        this.setAntialias(true);
    }

    @Override
    public void initPath() {
        this.initPath(PATH_DRAW);
    }

    @Override
    public void closePath() {
        if (!this.pathEmpty && this.canvas != null && this.paint != null && this.path != null) {
            if ((this.style & PATH_FILL) != 0 && this.background != null) {
                this.paint.setStyle(Paint.Style.FILL);
                this.paint.setColor(this.background.toArgb(this.alpha));
                this.canvas.drawPath(this.path, this.paint);
            }
            if ((this.style & PATH_DRAW) != 0 && this.foreground != null) {
                this.paint.setStyle(Paint.Style.STROKE);
                this.paint.setColor(this.foreground.toArgb(this.alpha));
                this.canvas.drawPath(this.path, this.paint);
            }
        }
        this.style = 0;
        this.path = null;
        this.pathEmpty = true;
        this.setAntialias(false);
    }

    @Override
    public void dispose() {
        this.canvas = null;
        this.paint = null;
        this.path = null;
    }

    @Override
    public boolean isDisposed() {
        return (this.canvas == null || this.paint == null);
    }

    @Override
    public void addCircle(float x, float y, float width) {
        if (this.path != null) {
            this.path.addCircle(x, y, width / 2f, Path.Direction.CW);
            this.pathEmpty = false;
        }
    }

    @Override
    public void addRectangle(float x, float y, float width, float height) {
        if (this.path != null) {
            this.rectF.set(x, y, x + width, y + height);
            this.path.addRect(this.rectF, Path.Direction.CW);
            this.pathEmpty = false;
        }
    }

    @Override
    public void addRoundedRectangle(float x, float y, float width, float height, float borderRadius) {
        if (this.path != null) {
            this.rectF.set(x, y, x + width, y + height);
            this.path.addRoundRect(this.rectF, borderRadius, borderRadius, Path.Direction.CW);
            this.pathEmpty = false;
        }
    }

    @Override
    public void lineTo(float x, float y) {
        if (this.path != null) {
            this.path.lineTo(x, y);
            this.pathEmpty = false;
        }
    }

    @Override
    public void moveTo(float x, float y) {
        if (this.path != null) {
            this.path.moveTo(x, y);
            this.pathEmpty = false;
        }
    }

    @Override
    public void cubicTo(float xc1, float yc1, float xc2, float yc2, float x1, float y1) {
        if (this.path != null) {
            this.path.cubicTo(xc1, yc1, xc2, yc2, x1, y1);
            this.pathEmpty = false;
        }
    }

    @Override
    public void drawImage(UIImage image, float x, float y) {
        if (this.canvas != null && image instanceof AndroidImage && !image.isDisposed()) {
            this.canvas.drawBitmap(((AndroidImage) image).getBitmap(), x, y, this.paint);
        }
    }

    @Override
    public void drawImage(UIImage image, float srcX, float srcY, float srcWidth, float srcHeight,
                          float destX, float destY, float destWidth, float destHeight) {
        if (this.canvas != null && image instanceof AndroidImage && !image.isDisposed()) {
            Rect src = toRect(srcX, srcY, srcX + srcWidth, srcY + srcHeight);
            Rect dst = toRect(destX, destY, destX + destWidth, destY + destHeight);
            this.canvas.drawBitmap(((AndroidImage) image).getBitmap(), src, dst, this.paint);
        }
    }

    @Override
    public void drawString(String text, float x, float y) {
        if (this.canvas != null && this.paint != null && text != null && this.foreground != null) {
            this.paint.setStyle(Paint.Style.FILL);
            this.paint.setColor(this.foreground.toArgb(this.alpha));
            this.canvas.drawText(text, x, y, this.paint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = Math.max(0, Math.min(255, alpha));
    }

    @Override
    public void setAntialias(boolean antialias) {
        if (this.paint != null) {
            this.paint.setAntiAlias(antialias);
        }
    }

    @Override
    public void setFont(UIFont font) {
        if (this.paint != null && font instanceof AndroidFont && !font.isDisposed()) {
            int tfStyle = (font.isBold() ? Typeface.BOLD : 0) | (font.isItalic() ? Typeface.ITALIC : 0);
            this.paint.setTypeface(Typeface.create(font.getName(), tfStyle));
            this.paint.setTextSize(font.getHeight());
        }
    }

    @Override
    public void setForeground(UIColor color) {
        if (color instanceof AndroidColor) {
            this.foreground = (AndroidColor) color;
        }
    }

    @Override
    public void setBackground(UIColor color) {
        if (color instanceof AndroidColor) {
            this.background = (AndroidColor) color;
        }
    }

    @Override
    public void setLineStyleSolid() {
        if (this.paint != null) {
            this.paint.setPathEffect(null);
        }
    }

    @Override
    public void setLineStyleDash() {
        if (this.paint != null) {
            this.paint.setPathEffect(new DashPathEffect(new float[]{4f, 2f}, 0f));
        }
    }

    @Override
    public void setLineStyleDashDot() {
        if (this.paint != null) {
            this.paint.setPathEffect(new DashPathEffect(new float[]{4f, 1.5f, 1f, 1.5f}, 0f));
        }
    }

    @Override
    public void setLineStyleDot() {
        if (this.paint != null) {
            this.paint.setPathEffect(new DashPathEffect(new float[]{1.5f, 1.5f}, 0f));
        }
    }

    @Override
    public void setLineWidth(float lineWidth) {
        if (this.paint != null) {
            this.paint.setStrokeWidth(lineWidth);
        }
    }

    @Override
    public float getFontSize() {
        return this.paint != null ? Math.round(this.paint.getTextSize()) : 0f;
    }

    @Override
    public float getFMBaseLine() {
        return 0f;
    }

    @Override
    public float getFMTopLine() {
        return -((this.getFMAscent() / 10f) * 8f);
    }

    @Override
    public float getFMMiddleLine() {
        return -((this.getFMAscent() / 10f) * 4f);
    }

    public float getFMAscent() {
        if (this.paint == null) {
            return 0f;
        }
        this.paint.setStyle(Paint.Style.FILL);
        return this.paint.getFontMetrics().ascent;
    }

    @Override
    public float getFMHeight() {
        return (this.getFMTopLine() - this.getFMBaseLine());
    }

    @Override
    public float getFMWidth(String text) {
        if (this.paint == null || text == null || text.isEmpty()) {
            return 0f;
        }
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.getTextBounds(text, 0, text.length(), this.textBounds);
        return this.textBounds.width();
    }

    private static Rect toRect(float left, float top, float right, float bottom) {
        return new Rect(Math.round(left), Math.round(top), Math.round(right), Math.round(bottom));
    }
}
