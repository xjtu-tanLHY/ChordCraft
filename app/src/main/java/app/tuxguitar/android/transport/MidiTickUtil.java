package app.tuxguitar.android.transport;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiRepeatController;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * Converts between sequencer MIDI ticks (expanded for repeats and loop ranges)
 * and TuxGuitar song measure/beat start positions.
 */
public final class MidiTickUtil {

	private MidiTickUtil() {
	}

	public static long getStart(TGContext context, long tick) {
		long startPoint = getStartPoint(context);
		long start = startPoint;
		long length = 0;

		TGSong song = TGDocumentManager.getInstance(context).getSong();
		if (song == null || song.isEmpty()) {
			return startPoint;
		}
		MidiRepeatController controller = new MidiRepeatController(song, getSHeader(context), getEHeader(context));
		while (!controller.finished()) {
			TGMeasureHeader header = song.getMeasureHeader(controller.getIndex());
			controller.process();
			if (controller.shouldPlay() && header != null) {
				start += length;
				length = header.getLength();

				if (tick >= start && tick < (start + length)) {
					return header.getStart() + (tick - start);
				}
			}
		}
		return (tick < startPoint ? startPoint : start);
	}

	public static long getTick(TGContext context, long start) {
		long startPoint = getStartPoint(context);
		long tick = startPoint;
		long length = 0;

		TGSong song = TGDocumentManager.getInstance(context).getSong();
		if (song == null || song.isEmpty()) {
			return startPoint;
		}
		MidiRepeatController controller = new MidiRepeatController(song, getSHeader(context), getEHeader(context));
		while (!controller.finished()) {
			TGMeasureHeader header = song.getMeasureHeader(controller.getIndex());
			controller.process();
			if (controller.shouldPlay() && header != null) {
				tick += length;
				length = header.getLength();

				if (start >= header.getStart() && start < (header.getStart() + length)) {
					return tick + (start - header.getStart());
				}
			}
		}
		return (start < startPoint ? startPoint : tick);
	}

	private static long getStartPoint(TGContext context) {
		MidiPlayer midiPlayer = MidiPlayer.getInstance(context);
		midiPlayer.updateLoop(false);
		return midiPlayer.getLoopSPosition();
	}

	public static int getSHeader(TGContext context) {
		return MidiPlayer.getInstance(context).getLoopSHeader();
	}

	public static int getEHeader(TGContext context) {
		return MidiPlayer.getInstance(context).getLoopEHeader();
	}
}
