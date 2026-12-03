package com.chordcraft.android.canvas;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import java.io.InputStream;

import app.tuxguitar.ui.resource.UIImage;
import app.tuxguitar.ui.resource.UIPainter;

/**
 * Android {@link UIImage} implementation backed by {@link Bitmap}.
 */
public class AndroidImage implements UIImage {

    private Bitmap bitmap;

    public AndroidImage(float width, float height) {
        int w = Math.max(1, Math.round(width));
        int h = Math.max(1, Math.round(height));
        this.bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    }

    public AndroidImage(InputStream stream) {
        this.bitmap = BitmapFactory.decodeStream(stream);
    }

    @Override
    public void dispose() {
        if (!this.isDisposed()) {
            this.bitmap.recycle();
            this.bitmap = null;
        }
    }

    @Override
    public boolean isDisposed() {
        return (this.bitmap == null || this.bitmap.isRecycled());
    }

    public Bitmap getBitmap() {
        return this.bitmap;
    }

    @Override
    public float getWidth() {
        return this.bitmap != null ? this.bitmap.getWidth() : 0f;
    }

    @Override
    public float getHeight() {
        return this.bitmap != null ? this.bitmap.getHeight() : 0f;
    }

    @Override
    public UIPainter createPainter() {
        return new AndroidPainter(new Canvas(this.bitmap));
    }
}
