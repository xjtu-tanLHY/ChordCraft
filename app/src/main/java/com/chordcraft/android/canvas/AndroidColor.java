package com.chordcraft.android.canvas;

import android.graphics.Color;

import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;

/**
 * Android {@link UIColor} implementation backed by {@link UIColorModel}.
 */
public class AndroidColor implements UIColor {

    private UIColorModel model;

    public AndroidColor(UIColorModel model) {
        this.model = (model != null ? model : new UIColorModel(0, 0, 0));
    }

    @Override
    public void dispose() {
        this.model = null;
    }

    @Override
    public boolean isDisposed() {
        return this.model == null;
    }

    @Override
    public int getRed() {
        return this.model != null ? this.model.getRed() : 0;
    }

    @Override
    public int getGreen() {
        return this.model != null ? this.model.getGreen() : 0;
    }

    @Override
    public int getBlue() {
        return this.model != null ? this.model.getBlue() : 0;
    }

    public int toArgb(int alpha) {
        if (this.model == null) {
            return Color.TRANSPARENT;
        }
        int clampedAlpha = Math.max(0, Math.min(255, alpha));
        return Color.argb(clampedAlpha, this.model.getRed(), this.model.getGreen(), this.model.getBlue());
    }
}
