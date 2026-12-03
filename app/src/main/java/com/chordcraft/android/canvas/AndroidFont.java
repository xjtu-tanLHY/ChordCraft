package com.chordcraft.android.canvas;

import app.tuxguitar.ui.resource.UIFont;
import app.tuxguitar.ui.resource.UIFontModel;

/**
 * Android {@link UIFont} implementation backed by {@link UIFontModel}.
 */
public class AndroidFont implements UIFont {

    private UIFontModel model;

    public AndroidFont(UIFontModel model) {
        this.model = (model != null ? model : new UIFontModel());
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
    public String getName() {
        return this.model != null ? this.model.getName() : "sans-serif";
    }

    @Override
    public float getHeight() {
        return this.model != null ? this.model.getHeight() : 10f;
    }

    @Override
    public boolean isBold() {
        return this.model != null && this.model.isBold();
    }

    @Override
    public boolean isItalic() {
        return this.model != null && this.model.isItalic();
    }
}
