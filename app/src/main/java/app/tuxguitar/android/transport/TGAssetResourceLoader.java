package app.tuxguitar.android.transport;

import android.content.res.AssetManager;

import app.tuxguitar.resource.TGResourceException;
import app.tuxguitar.resource.TGResourceLoader;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;

/**
 * {@link TGResourceLoader} backed by Android's {@link AssetManager} with
 * fallback to a delegate loader or the application {@link ClassLoader}.
 */
public class TGAssetResourceLoader implements TGResourceLoader {

	private final AssetManager assetManager;
	private final TGResourceLoader delegate;
	private final ClassLoader classLoader;

	public TGAssetResourceLoader(AssetManager assetManager, TGResourceLoader delegate) {
		this.assetManager = assetManager;
		this.delegate = delegate;
		this.classLoader = TGAssetResourceLoader.class.getClassLoader();
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> Class<T> loadClass(String name) throws TGResourceException {
		if (this.delegate != null) {
			try {
				Class<T> loaded = this.delegate.loadClass(name);
				if (loaded != null) {
					return loaded;
				}
			} catch (Throwable ignored) {
				// Fall through to Class.forName
			}
		}
		try {
			return (Class<T>) Class.forName(name);
		} catch (Throwable e) {
			throw new TGResourceException(e);
		}
	}

	@Override
	public InputStream getResourceAsStream(String name) throws TGResourceException {
		if (name == null) {
			return null;
		}
		if (this.assetManager != null) {
			String normalized = name.startsWith("/") ? name.substring(1) : name;
			try {
				return new BufferedInputStream(this.assetManager.open(normalized));
			} catch (IOException ignored) {
				// Not an asset; fall back to delegate or classpath.
			}
		}
		if (this.delegate != null) {
			InputStream stream = this.delegate.getResourceAsStream(name);
			if (stream != null) {
				return stream;
			}
		}
		if (this.classLoader != null) {
			String normalized = name.startsWith("/") ? name.substring(1) : name;
			return this.classLoader.getResourceAsStream(normalized);
		}
		return null;
	}

	@Override
	public URL getResource(String name) throws TGResourceException {
		if (this.delegate != null) {
			URL url = this.delegate.getResource(name);
			if (url != null) {
				return url;
			}
		}
		if (this.classLoader != null && name != null) {
			String normalized = name.startsWith("/") ? name.substring(1) : name;
			return this.classLoader.getResource(normalized);
		}
		return null;
	}

	@Override
	public Enumeration<URL> getResources(String name) throws TGResourceException {
		if (this.delegate != null) {
			Enumeration<URL> urls = this.delegate.getResources(name);
			if (urls != null) {
				return urls;
			}
		}
		if (this.classLoader != null && name != null) {
			try {
				String normalized = name.startsWith("/") ? name.substring(1) : name;
				return this.classLoader.getResources(normalized);
			} catch (IOException e) {
				throw new TGResourceException(e);
			}
		}
		return Collections.emptyEnumeration();
	}
}
