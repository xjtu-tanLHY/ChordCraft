package com.chordcraft.android.canvas;

import java.io.InputStream;

import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.resource.UIFont;
import app.tuxguitar.ui.resource.UIFontModel;
import app.tuxguitar.ui.resource.UIImage;
import app.tuxguitar.ui.resource.UIResourceFactory;

/**
 * Android {@link UIResourceFactory} creating {@link AndroidColor},
 * {@link AndroidFont}, and {@link AndroidImage} instances.
 */
public class AndroidResourceFactory implements UIResourceFactory {

    @Override
    public UIColor createColor(int red, int green, int blue) {
        return createColor(new UIColorModel(red, green, blue));
    }

    @Override
    public UIColor createColor(UIColorModel model) {
        return new AndroidColor(model);
    }

    @Override
    public UIFont createFont(String name, float height, boolean bold, boolean italic) {
        return createFont(new UIFontModel(name, height, bold, italic));
    }

    @Override
    public UIFont createFont(UIFontModel model) {
        return new AndroidFont(model);
    }

    @Override
    public UIImage createImage(float width, float height) {
        return new AndroidImage(width, height);
    }

    @Override
    public UIImage createImage(InputStream inputStream) {
        return new AndroidImage(inputStream);
    }
}
