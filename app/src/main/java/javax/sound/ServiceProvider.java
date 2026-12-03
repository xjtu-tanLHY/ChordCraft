package javax.sound;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import app.tuxguitar.resource.TGResourceManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGServiceReader;

public class ServiceProvider {

	private static TGContext context;

	public static void setContext(TGContext context) {
		ServiceProvider.context = context;
	}

	public static List<?> getProviders(Class<?> providerClass) {
		List<Object> providers = new ArrayList<Object>();

		if (ServiceProvider.context != null
				&& TGResourceManager.getInstance(ServiceProvider.context).getResourceLoader() != null) {
			try {
				Iterator<?> it = TGServiceReader.lookupProviders(
						providerClass,
						TGResourceManager.getInstance(ServiceProvider.context));
				while (it.hasNext()) {
					providers.add(it.next());
				}
			} catch (Throwable ignored) {
				// Fall back to built-in Android Gervill / AudioTrack providers below.
			}
		}

		if (providers.isEmpty() && providerClass != null) {
			addBuiltinProviders(providerClass.getName(), providers);
		}

		if (providers.isEmpty()) {
			throw new RuntimeException("Invalid provider class: " + providerClass);
		}

		return providers;
	}

	private static void addBuiltinProviders(String className, List<Object> providers) {
		if ("javax.sound.sampled.spi.MixerProvider".equals(className)) {
			tryAdd("app.tuxguitar.android.sound.TGMixerProvider", providers);
		} else if ("javax.sound.midi.spi.MidiDeviceProvider".equals(className)) {
			tryAdd("media.sound.SoftProvider", providers);
		} else if ("javax.sound.midi.spi.SoundbankReader".equals(className)) {
			tryAdd("media.sound.SF2SoundbankReader", providers);
			tryAdd("media.sound.DLSSoundbankReader", providers);
			tryAdd("media.sound.AudioFileSoundbankReader", providers);
		} else if ("javax.sound.sampled.spi.AudioFileReader".equals(className)) {
			tryAdd("media.sound.WaveFloatFileReader", providers);
			tryAdd("media.sound.WaveExtensibleFileReader", providers);
		} else if ("javax.sound.sampled.spi.AudioFileWriter".equals(className)) {
			tryAdd("media.sound.WaveFloatFileWriter", providers);
		}
	}

	private static void tryAdd(String implClassName, List<Object> providers) {
		try {
			Class<?> clazz = Class.forName(implClassName);
			providers.add(clazz.getDeclaredConstructor().newInstance());
		} catch (Throwable ignored) {
			// Skip unavailable provider.
		}
	}
}
