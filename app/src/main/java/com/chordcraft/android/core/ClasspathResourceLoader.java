package com.chordcraft.android.core;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;

import app.tuxguitar.resource.TGResourceException;
import app.tuxguitar.resource.TGResourceLoader;

/**
 * Classpath backed {@link TGResourceLoader}.
 *
 * <p>TuxGuitar discovers its format plugins (Guitar Pro, MIDI, ASCII, LilyPond, ...) through
 * {@code META-INF/services/app.tuxguitar.util.plugin.TGPlugin}. {@code TGResourceManager} starts
 * without any loader, so {@code getResources()} returned {@code null} and every plugin lookup
 * failed - which silently disabled all non-native import/export formats. Installing this loader
 * before connecting the plugins restores them.</p>
 */
public class ClasspathResourceLoader implements TGResourceLoader {

    private final ClassLoader classLoader;

    public ClasspathResourceLoader() {
        this(ClasspathResourceLoader.class.getClassLoader());
    }

    public ClasspathResourceLoader(ClassLoader classLoader) {
        this.classLoader = classLoader != null ? classLoader : ClassLoader.getSystemClassLoader();
    }

    private static String normalize(String name) {
        if (name == null) {
            return null;
        }
        return name.startsWith("/") ? name.substring(1) : name;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Class<T> loadClass(String name) throws TGResourceException {
        if (name == null) {
            throw new TGResourceException("Class name is null");
        }
        try {
            return (Class<T>) Class.forName(name, true, this.classLoader);
        } catch (Throwable t) {
            throw new TGResourceException(t);
        }
    }

    @Override
    public InputStream getResourceAsStream(String name) throws TGResourceException {
        String normalized = normalize(name);
        if (normalized == null) {
            return null;
        }
        InputStream stream = this.classLoader.getResourceAsStream(normalized);
        if (stream == null && normalized.startsWith("META-INF/services/")) {
            stream = ClasspathResourceLoader.class.getResourceAsStream("/" + normalized);
        }
        return stream;
    }

    @Override
    public URL getResource(String name) throws TGResourceException {
        String normalized = normalize(name);
        if (normalized == null) {
            return null;
        }
        URL url = this.classLoader.getResource(normalized);
        if (url == null && normalized.startsWith("META-INF/services/")) {
            url = ClasspathResourceLoader.class.getResource("/" + normalized);
        }
        return url;
    }

    @Override
    public Enumeration<URL> getResources(String name) throws TGResourceException {
        String normalized = normalize(name);
        if (normalized == null) {
            return Collections.emptyEnumeration();
        }
        try {
            Enumeration<URL> urls = this.classLoader.getResources(normalized);
            if (urls != null && urls.hasMoreElements()) {
                return urls;
            }
            URL fallback = getResource(normalized);
            if (fallback != null) {
                return Collections.enumeration(Collections.singletonList(fallback));
            }
            return Collections.emptyEnumeration();
        } catch (IOException e) {
            throw new TGResourceException(e);
        }
    }
}
