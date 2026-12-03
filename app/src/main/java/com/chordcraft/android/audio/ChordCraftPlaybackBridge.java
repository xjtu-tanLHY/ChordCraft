package com.chordcraft.android.audio;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import app.tuxguitar.android.midi.port.gervill.MidiOutputPortProviderImpl;
import app.tuxguitar.android.transport.MidiTickUtil;
import app.tuxguitar.android.transport.TGAssetResourceLoader;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.player.base.MidiOutputPort;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerEvent;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.player.impl.sequencer.MidiSequencerProviderImpl;
import app.tuxguitar.resource.TGResourceLoader;
import app.tuxguitar.resource.TGResourceManager;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadHandler;
import app.tuxguitar.thread.TGThreadLoop;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.thread.TGThreadPriority;
import app.tuxguitar.util.TGContext;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sound.ServiceProvider;

/**
 * Bridges TuxGuitar's {@link MidiPlayer}, {@code MidiSequencerImpl}, and
 * Gervill/Android MIDI output ports to ChordCraft Android UI & score state.
 */
public class ChordCraftPlaybackBridge implements TGEventListener {

	private static final long POLL_INTERVAL_MS = 33L;
	private static final int DEFAULT_PREVIEW_VELOCITY = 96;

	public interface PlaybackStateListener {
		void onPlaybackStateChanged(boolean isPlaying, int measureNumber, int beatIndex);
	}

	private final Context androidContext;
	private final TGContext tgContext;
	private final MidiPlayer midiPlayer;
	private final Handler mainHandler;
	private final CopyOnWriteArrayList<PlaybackStateListener> listeners = new CopyOnWriteArrayList<>();

	private final AtomicBoolean initialized = new AtomicBoolean(false);
	private final AtomicBoolean released = new AtomicBoolean(false);
	private final ThreadLocal<Boolean> dispatchingCallback = new ThreadLocal<Boolean>() {
		@Override
		protected Boolean initialValue() {
			return Boolean.FALSE;
		}
	};

	private volatile int activeTrackNumber = 1;
	private volatile boolean lastPlaying = false;
	private volatile int lastMeasureNumber = 1;
	private volatile int lastBeatIndex = 0;

	private final Runnable pollRunnable = new Runnable() {
		@Override
		public void run() {
			if (released.get()) {
				return;
			}
			pollPlaybackPosition();
			if (midiPlayer.isRunning() && mainHandler != null) {
				mainHandler.postDelayed(this, POLL_INTERVAL_MS);
			}
		}
	};

	public ChordCraftPlaybackBridge(Context androidContext) {
		this(androidContext, new TGContext());
	}

	public ChordCraftPlaybackBridge(Context androidContext, TGContext tgContext) {
		this.androidContext = androidContext != null ? androidContext.getApplicationContext() : null;
		this.tgContext = tgContext != null ? tgContext : new TGContext();
		this.mainHandler = Looper.getMainLooper() != null ? new Handler(Looper.getMainLooper()) : null;
		this.midiPlayer = MidiPlayer.getInstance(this.tgContext);

		ensureInitialized();
	}

	public TGContext getTGContext() {
		return this.tgContext;
	}

	public MidiPlayer getMidiPlayer() {
		return this.midiPlayer;
	}

	public void addPlaybackStateListener(PlaybackStateListener listener) {
		if (listener != null && !this.listeners.contains(listener)) {
			this.listeners.add(listener);
		}
	}

	public void removePlaybackStateListener(PlaybackStateListener listener) {
		if (listener != null) {
			this.listeners.remove(listener);
		}
	}

	public void setActiveTrackNumber(int trackNumber) {
		this.activeTrackNumber = Math.max(1, trackNumber);
	}

	public void setSong(TGSong song) {
		if (this.released.get() || song == null) {
			return;
		}
		TGDocumentManager docManager = TGDocumentManager.getInstance(this.tgContext);
		if (docManager.getSong() != song) {
			docManager.setSong(song);
		}
		syncSongAndChannels();
	}

	public void syncSongAndChannels() {
		if (this.released.get()) {
			return;
		}
		ensureInitialized();
		try {
			this.midiPlayer.updateTracks();
			if (this.midiPlayer.isRunning()) {
				this.midiPlayer.updateChannels();
			}
		} catch (MidiPlayerException e) {
			e.printStackTrace();
		}
	}

	public void play() {
		if (this.released.get() || Boolean.TRUE.equals(this.dispatchingCallback.get())) {
			return;
		}
		ensureInitialized();
		if (this.midiPlayer.isRunning()) {
			return;
		}
		try {
			TGSong song = TGDocumentManager.getInstance(this.tgContext).getSong();
			if (song == null || song.isEmpty()) {
				return;
			}
			this.midiPlayer.getMode().reset();
			this.midiPlayer.play();
			startPolling();
		} catch (MidiPlayerException e) {
			e.printStackTrace();
			notifyPlaybackState(false, this.lastMeasureNumber, this.lastBeatIndex);
		}
	}

	public void pause() {
		if (this.released.get() || Boolean.TRUE.equals(this.dispatchingCallback.get())) {
			return;
		}
		if (this.midiPlayer.isRunning()) {
			this.midiPlayer.pause();
		}
		stopPolling();
		pollPlaybackPosition();
	}

	public void stop() {
		if (this.released.get() || Boolean.TRUE.equals(this.dispatchingCallback.get())) {
			return;
		}
		this.midiPlayer.reset();
		stopPolling();
		this.lastPlaying = false;
		this.lastMeasureNumber = 1;
		this.lastBeatIndex = 0;
		notifyPlaybackState(false, 1, 0);
	}

	public void togglePlayPause() {
		if (isPlaying()) {
			pause();
		} else {
			play();
		}
	}

	public void seekToMeasure(int measureNumber) {
		if (this.released.get()) {
			return;
		}
		TGSong song = TGDocumentManager.getInstance(this.tgContext).getSong();
		TGSongManager songManager = TGDocumentManager.getInstance(this.tgContext).getSongManager();
		if (song == null || songManager == null || song.isEmpty()) {
			return;
		}
		int clamped = Math.max(1, Math.min(measureNumber, song.countMeasureHeaders()));
		TGMeasureHeader header = songManager.getMeasureHeader(song, clamped);
		if (header != null) {
			long tick = MidiTickUtil.getTick(this.tgContext, header.getStart());
			this.midiPlayer.setTickPosition(tick);
			this.lastMeasureNumber = clamped;
			this.lastBeatIndex = 0;
			notifyPlaybackState(isPlaying(), clamped, 0);
		}
	}

	public void setLoopRange(int startMeasure, int endMeasure) {
		MidiPlayerMode mode = this.midiPlayer.getMode();
		if (startMeasure <= 0 || endMeasure < startMeasure) {
			clearLoopRange();
			return;
		}
		mode.setLoop(true);
		mode.setLoopSHeader(startMeasure);
		mode.setLoopEHeader(endMeasure);
		this.midiPlayer.updateLoop(false);
	}

	public void clearLoopRange() {
		MidiPlayerMode mode = this.midiPlayer.getMode();
		mode.setLoop(false);
		mode.setLoopSHeader(-1);
		mode.setLoopEHeader(-1);
		this.midiPlayer.updateLoop(false);
	}

	public void setSpeedMultiplier(float multiplier) {
		float clamped = Math.max(0.25f, Math.min(3.0f, multiplier));
		int percent = Math.round(clamped * 100.0f);
		MidiPlayerMode mode = this.midiPlayer.getMode();
		mode.setType(MidiPlayerMode.TYPE_SIMPLE);
		mode.setSimplePercent(percent);
		mode.setCurrentPercent(percent);
	}

	public float getSpeedMultiplier() {
		return this.midiPlayer.getMode().getCurrentPercent() / 100.0f;
	}

	public void setMetronomeEnabled(boolean enabled) {
		this.midiPlayer.setMetronomeEnabled(enabled);
	}

	public boolean isMetronomeEnabled() {
		return this.midiPlayer.isMetronomeEnabled();
	}

	public boolean isPlaying() {
		return this.midiPlayer.isRunning();
	}

	public int getCurrentMeasureNumber() {
		return this.lastMeasureNumber;
	}

	public int getCurrentBeatIndex() {
		return this.lastBeatIndex;
	}

	public void previewNote(int trackNumber, int stringNumber, int fret) {
		TGSong song = TGDocumentManager.getInstance(this.tgContext).getSong();
		TGSongManager songManager = TGDocumentManager.getInstance(this.tgContext).getSongManager();
		if (song == null || songManager == null) {
			return;
		}
		TGTrack track = songManager.getTrack(song, trackNumber);
		if (track != null) {
			previewNote(track, stringNumber, fret);
		}
	}

	public void previewNote(TGTrack track, int stringNumber, int fret) {
		if (this.released.get() || track == null) {
			return;
		}
		ensureInitialized();
		if (stringNumber < 1 || stringNumber > track.stringCount()) {
			return;
		}
		TGSongManager songManager = TGDocumentManager.getInstance(this.tgContext).getSongManager();
		TGNote note = songManager.getFactory().newNote();
		note.setString(stringNumber);
		note.setValue(Math.max(0, fret));
		note.setVelocity(DEFAULT_PREVIEW_VELOCITY);
		this.midiPlayer.playBeat(track, Collections.singletonList(note));
	}

	public void release() {
		if (!this.released.compareAndSet(false, true)) {
			return;
		}
		stopPolling();
		this.midiPlayer.removeListener(this);
		this.midiPlayer.close();
		this.listeners.clear();
		ServiceProvider.setContext(null);
	}

	@Override
	public void processEvent(TGEvent event) {
		if (this.released.get() || !(event instanceof MidiPlayerEvent)) {
			return;
		}
		Integer type = event.getAttribute(MidiPlayerEvent.PROPERTY_NOTIFICATION_TYPE);
		if (type == null) {
			return;
		}
		if (type == MidiPlayerEvent.NOTIFY_STARTED) {
			startPolling();
			pollPlaybackPosition();
		} else if (type == MidiPlayerEvent.NOTIFY_STOPPED) {
			stopPolling();
			pollPlaybackPosition();
		} else if (type == MidiPlayerEvent.NOTIFY_LOOP) {
			pollPlaybackPosition();
		}
	}

	private void ensureInitialized() {
		if (!this.initialized.compareAndSet(false, true)) {
			return;
		}
		if (this.androidContext != null) {
			this.tgContext.setAttribute(
					app.tuxguitar.android.midi.port.MidiOutputPortProviderImpl.ATTRIBUTE_ANDROID_CONTEXT,
					this.androidContext);

			TGResourceManager resourceManager = TGResourceManager.getInstance(this.tgContext);
			TGResourceLoader existing = resourceManager.getResourceLoader();
			if (!(existing instanceof TGAssetResourceLoader)) {
				resourceManager.setResourceLoader(
						new TGAssetResourceLoader(this.androidContext.getAssets(), existing));
			}
		}

		TGThreadManager threadManager = TGThreadManager.getInstance(this.tgContext);
		if (threadManager.getThreadHandler() == null) {
			threadManager.setThreadHandler(new DefaultAndroidThreadHandler());
		}

		ServiceProvider.setContext(this.tgContext);
		this.midiPlayer.addListener(this);

		try {
			this.midiPlayer.addSequencerProvider(new MidiSequencerProviderImpl(this.tgContext), true);
		} catch (Throwable t) {
			t.printStackTrace();
		}

		try {
			final MidiOutputPortProviderImpl gervillProvider = new MidiOutputPortProviderImpl(this.tgContext);
			this.midiPlayer.addOutputPortProvider(gervillProvider, true);

			app.tuxguitar.android.midi.port.MidiOutputPortProviderImpl androidMidiProvider =
					new app.tuxguitar.android.midi.port.MidiOutputPortProviderImpl(this.tgContext);
			this.midiPlayer.addOutputPortProvider(androidMidiProvider, false);

			Thread audioInitThread = new Thread(() -> {
				try {
					if (!this.released.get() && this.midiPlayer.getOutputPort() == null) {
						List<MidiOutputPort> ports = gervillProvider.listPorts();
						if (!ports.isEmpty()) {
							this.midiPlayer.openOutputPort(ports.get(0).getKey(), true);
						}
					}
				} catch (Throwable t) {
					t.printStackTrace();
				}
			}, "ChordCraft-AudioInit");
			audioInitThread.setDaemon(true);
			audioInitThread.start();
		} catch (Throwable t) {
			t.printStackTrace();
		}
	}

	private void startPolling() {
		if (this.mainHandler != null && !this.released.get()) {
			this.mainHandler.removeCallbacks(this.pollRunnable);
			this.mainHandler.post(this.pollRunnable);
		}
	}

	private void stopPolling() {
		if (this.mainHandler != null) {
			this.mainHandler.removeCallbacks(this.pollRunnable);
		}
	}

	private void pollPlaybackPosition() {
		boolean playing = this.midiPlayer.isRunning();
		int measureNumber = this.lastMeasureNumber;
		int beatIndex = this.lastBeatIndex;

		TGSong song = TGDocumentManager.getInstance(this.tgContext).getSong();
		TGSongManager songManager = TGDocumentManager.getInstance(this.tgContext).getSongManager();
		if (song != null && songManager != null && !song.isEmpty()) {
			long start = MidiTickUtil.getStart(this.tgContext, this.midiPlayer.getTickPosition());
			TGMeasureHeader header = songManager.getMeasureHeaderAt(song, start);
			if (header != null) {
				measureNumber = header.getNumber();
				TGTrack track = songManager.getTrack(song, this.activeTrackNumber);
				if (track == null && song.countTracks() > 0) {
					track = song.getTrack(0);
				}
				if (track != null) {
					TGMeasure measure = songManager.getTrackManager().getMeasure(track, measureNumber);
					if (measure != null) {
						TGBeat beat = songManager.getMeasureManager().getBeatIn(measure, start);
						if (beat != null) {
							int idx = measure.getBeats().indexOf(beat);
							beatIndex = Math.max(0, idx);
						} else {
							beatIndex = 0;
						}
					}
				}
			}
		}

		if (playing != this.lastPlaying
				|| measureNumber != this.lastMeasureNumber
				|| beatIndex != this.lastBeatIndex) {
			this.lastPlaying = playing;
			this.lastMeasureNumber = measureNumber;
			this.lastBeatIndex = beatIndex;
			notifyPlaybackState(playing, measureNumber, beatIndex);
		}
	}

	private void notifyPlaybackState(final boolean playing, final int measureNumber, final int beatIndex) {
		if (this.listeners.isEmpty()) {
			return;
		}
		Runnable dispatch = new Runnable() {
			@Override
			public void run() {
				if (Boolean.TRUE.equals(dispatchingCallback.get())) {
					return;
				}
				dispatchingCallback.set(Boolean.TRUE);
				try {
					for (PlaybackStateListener listener : listeners) {
						listener.onPlaybackStateChanged(playing, measureNumber, beatIndex);
					}
				} finally {
					dispatchingCallback.set(Boolean.FALSE);
				}
			}
		};
		if (this.mainHandler != null && Looper.myLooper() != Looper.getMainLooper()) {
			this.mainHandler.post(dispatch);
		} else {
			dispatch.run();
		}
	}

	private static final class DefaultAndroidThreadHandler implements TGThreadHandler {
		@Override
		public void start(TGThreadPriority priority, Runnable runnable) {
			Thread thread = new Thread(runnable, "ChordCraft-Midi");
			if (priority == TGThreadPriority.HIGH) {
				thread.setPriority(Thread.MAX_PRIORITY);
			}
			thread.start();
		}

		@Override
		public void loop(final TGThreadLoop loop) {
			Thread thread = new Thread(new Runnable() {
				@Override
				public void run() {
					while (true) {
						Long delay = loop.process();
						if (delay == null || delay.longValue() == TGThreadLoop.BREAK.longValue()) {
							break;
						}
						if (delay.longValue() > 0L) {
							try {
								Thread.sleep(delay.longValue());
							} catch (InterruptedException e) {
								Thread.currentThread().interrupt();
								break;
							}
						}
					}
				}
			}, "ChordCraft-MidiLoop");
			thread.start();
		}

		@Override
		public void yield() {
			Thread.yield();
		}

		@Override
		public void dispose() {
			// No-op
		}

		@Override
		public Object getThreadId() {
			return Long.valueOf(Thread.currentThread().getId());
		}
	}
}
