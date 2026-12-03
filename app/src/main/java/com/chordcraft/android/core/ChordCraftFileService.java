package com.chordcraft.android.core;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.io.base.TGFileFormat;
import app.tuxguitar.io.base.TGFileFormatException;
import app.tuxguitar.io.base.TGFileFormatManager;
import app.tuxguitar.io.base.TGSongExporter;
import app.tuxguitar.io.base.TGSongReaderHandle;
import app.tuxguitar.io.base.TGSongStream;
import app.tuxguitar.io.base.TGSongStreamContext;
import app.tuxguitar.io.base.TGSongWriterHandle;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChord;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGString;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;
import app.tuxguitar.util.TGContext;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * File I/O service wrapping TuxGuitar's TGFileFormatManager, MusicXML exporter,
 * and Android Storage Access Framework (SAF) ContentResolver streams.
 */
public class ChordCraftFileService {

    private static final String[] PITCH_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private final TGContext tgContext;
    private final TGFactory tgFactory;

    public ChordCraftFileService(ChordCraftDocumentStore store) {
        this.tgContext = store.getTgContext();
        this.tgFactory = store.getSongManager().getFactory();
    }

    public TGSong openFromUri(Context context, Uri uri) throws IOException, TGFileFormatException {
        ContentResolver resolver = context.getContentResolver();
        String displayName = getDisplayName(context, uri);
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) {
                throw new IOException("Unable to open input stream for URI: " + uri);
            }
            return openFromStream(is, displayName);
        }
    }

    public TGSong openFromStream(InputStream inputStream, String fileNameHint) throws TGFileFormatException {
        TGFileFormatManager formatManager = TGFileFormatManager.getInstance(this.tgContext);
        TGSongReaderHandle handle = new TGSongReaderHandle();
        handle.setFactory(this.tgFactory);
        handle.setInputStream(inputStream);
        handle.setContext(new TGSongStreamContext());

        TGFileFormat format = detectFormatByName(formatManager, fileNameHint, true);
        if (format != null) {
            handle.setFormat(format);
        }
        formatManager.read(handle);
        return handle.getSong();
    }

    public void saveToUri(Context context, Uri uri, TGSong song, String formatCodeOrExtension)
            throws IOException, TGFileFormatException {
        ContentResolver resolver = context.getContentResolver();
        try (OutputStream os = resolver.openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException("Unable to open output stream for URI: " + uri);
            }
            saveToStream(os, song, formatCodeOrExtension);
        }
    }

    public void saveToStream(OutputStream outputStream, TGSong song, String formatCodeOrExtension)
            throws IOException, TGFileFormatException {
        String ext = normalizeExtension(formatCodeOrExtension);
        if ("musicxml".equals(ext) || "xml".equals(ext)) {
            exportMusicXml(song, outputStream);
            return;
        }
        // The ASCII writer registers the code "tab", but users (and the export dialog) naturally
        // ask for ".txt"/".text"/".ascii". Without this alias those exports failed with
        // "Unsupported export format".
        ext = normalizeWriterAlias(ext);

        TGFileFormatManager formatManager = TGFileFormatManager.getInstance(this.tgContext);
        TGFileFormat format = formatManager.findWriterFileFormatByCode(ext);
        if (format != null) {
            TGSongWriterHandle handle = new TGSongWriterHandle();
            handle.setFactory(this.tgFactory);
            handle.setSong(song);
            handle.setFormat(format);
            handle.setOutputStream(outputStream);
            handle.setContext(new TGSongStreamContext());
            formatManager.write(handle);
            return;
        }

        // Fallback to registered exporters if any
        for (TGSongExporter exporter : formatManager.getExporters()) {
            String providerId = exporter.getProviderId();
            if (providerId != null && providerId.toLowerCase().contains(ext)) {
                TGSongStreamContext streamCtx = new TGSongStreamContext();
                streamCtx.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG, song);
                TGSongStream stream = exporter.openStream(streamCtx);
                if (stream != null) {
                    stream.process();
                    return;
                }
            }
        }

        throw new TGFileFormatException("Unsupported export format: " + formatCodeOrExtension);
    }

    public List<String> getSupportedReadExtensions() {
        List<String> exts = new ArrayList<>();
        TGFileFormatManager fm = TGFileFormatManager.getInstance(this.tgContext);
        for (TGFileFormat fmt : fm.findReadFileFormats(null)) {
            if (fmt.getSupportedFormats() != null) {
                for (String code : fmt.getSupportedFormats()) {
                    if (!exts.contains(code)) {
                        exts.add(code);
                    }
                }
            }
        }
        return exts;
    }

    public List<String> getSupportedWriteExtensions() {
        List<String> exts = new ArrayList<>();
        TGFileFormatManager fm = TGFileFormatManager.getInstance(this.tgContext);
        for (TGFileFormat fmt : fm.findWriteFileFormats(null)) {
            if (fmt.getSupportedFormats() != null) {
                for (String code : fmt.getSupportedFormats()) {
                    if (!exts.contains(code)) {
                        exts.add(code);
                    }
                }
            }
        }
        for (TGSongExporter exporter : fm.getExporters()) {
            String providerId = exporter.getProviderId();
            if (providerId != null && !exts.contains(providerId)) {
                exts.add(providerId);
            }
        }
        if (!exts.contains("musicxml")) {
            exts.add("musicxml");
        }
        return exts;
    }

    public static String getDisplayName(Context context, Uri uri) {
        if (uri == null) {
            return "Untitled.tg";
        }
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        result = cursor.getString(idx);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (result == null) {
            String path = uri.getPath();
            if (path != null) {
                int cut = path.lastIndexOf('/');
                result = cut >= 0 ? path.substring(cut + 1) : path;
            }
        }
        return result != null ? result : "Untitled.tg";
    }

    /**
     * Exports a TGSong to MusicXML 3.1 (score-partwise).
     */
    public void exportMusicXml(TGSong song, OutputStream out) throws IOException {
        Writer w = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        w.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        w.write("<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 3.1 Partwise//EN\" "
                + "\"http://www.musicxml.org/dtds/partwise.dtd\">\n");
        w.write("<score-partwise version=\"3.1\">\n");

        w.write("  <work><work-title>" + escapeXml(song.getName()) + "</work-title></work>\n");
        w.write("  <identification>\n");
        if (song.getAuthor() != null && !song.getAuthor().isEmpty()) {
            w.write("    <creator type=\"composer\">" + escapeXml(song.getAuthor()) + "</creator>\n");
        }
        w.write("    <encoding><software>ChordCraft Android</software></encoding>\n");
        w.write("  </identification>\n");

        w.write("  <part-list>\n");
        for (int t = 0; t < song.countTracks(); t++) {
            TGTrack track = song.getTrack(t);
            w.write("    <score-part id=\"P" + track.getNumber() + "\">\n");
            w.write("      <part-name>" + escapeXml(track.getName()) + "</part-name>\n");
            w.write("    </score-part>\n");
        }
        w.write("  </part-list>\n");

        final int divisions = 960; // Matches TGDuration.QUARTER_TIME
        for (int t = 0; t < song.countTracks(); t++) {
            TGTrack track = song.getTrack(t);
            w.write("  <part id=\"P" + track.getNumber() + "\">\n");

            int prevTempo = -1;
            int prevNum = -1;
            int prevDenom = -1;
            int prevKey = Integer.MIN_VALUE;

            for (int mIdx = 0; mIdx < track.countMeasures(); mIdx++) {
                TGMeasure measure = track.getMeasure(mIdx);
                TGMeasureHeader header = measure.getHeader();
                w.write("    <measure number=\"" + header.getNumber() + "\">\n");

                int num = header.getTimeSignature().getNumerator();
                int denom = header.getTimeSignature().getDenominator().getValue();
                int key = measure.getKeySignature();
                if (mIdx == 0 || num != prevNum || denom != prevDenom || key != prevKey) {
                    w.write("      <attributes>\n");
                    if (mIdx == 0) {
                        w.write("        <divisions>" + divisions + "</divisions>\n");
                    }
                    if (mIdx == 0 || key != prevKey) {
                        w.write("        <key><fifths>" + key + "</fifths></key>\n");
                        prevKey = key;
                    }
                    if (mIdx == 0 || num != prevNum || denom != prevDenom) {
                        w.write("        <time><beats>" + num + "</beats><beat-type>" + denom + "</beat-type></time>\n");
                        prevNum = num;
                        prevDenom = denom;
                    }
                    if (mIdx == 0) {
                        w.write("        <clef><sign>TAB</sign><line>5</line></clef>\n");
                        w.write("        <staff-details>\n");
                        w.write("          <staff-lines>" + track.stringCount() + "</staff-lines>\n");
                        for (int s = 0; s < track.stringCount(); s++) {
                            TGString str = track.getString(s + 1);
                            int midi = str.getValue();
                            int stepIdx = ((midi % 12) + 12) % 12;
                            String step = PITCH_NAMES[stepIdx].substring(0, 1);
                            int octave = (midi / 12) - 1;
                            w.write("          <staff-tuning line=\"" + (track.stringCount() - s) + "\">"
                                    + "<tuning-step>" + step + "</tuning-step>");
                            if (PITCH_NAMES[stepIdx].length() > 1) {
                                w.write("<tuning-alter>1</tuning-alter>");
                            }
                            w.write("<tuning-octave>" + octave + "</tuning-octave></staff-tuning>\n");
                        }
                        w.write("        </staff-details>\n");
                    }
                    w.write("      </attributes>\n");
                }

                int tempo = header.getTempo().getQuarterValue();
                if (mIdx == 0 || tempo != prevTempo) {
                    w.write("      <direction placement=\"above\"><sound tempo=\"" + tempo + "\"/></direction>\n");
                    prevTempo = tempo;
                }

                for (int bIdx = 0; bIdx < measure.countBeats(); bIdx++) {
                    TGBeat beat = measure.getBeat(bIdx);
                    TGChord chord = beat.getChord();
                    if (chord != null && chord.getName() != null && !chord.getName().isEmpty()) {
                        String root = chord.getName().substring(0, 1).toUpperCase();
                        w.write("      <harmony><root><root-step>" + escapeXml(root) + "</root-step></root>"
                                + "<kind text=\"" + escapeXml(chord.getName()) + "\">major</kind></harmony>\n");
                    }

                    TGVoice voice = beat.getVoice(0);
                    int durTicks = (int) Math.max(1, voice.getDuration().getTime());
                    String noteType = durationToMusicXmlType(voice.getDuration().getValue());

                    if (voice.isRestVoice() || voice.countNotes() == 0) {
                        w.write("      <note><rest/><duration>" + durTicks + "</duration><voice>1</voice><type>"
                                + noteType + "</type></note>\n");
                    } else {
                        for (int nIdx = 0; nIdx < voice.countNotes(); nIdx++) {
                            TGNote note = voice.getNote(nIdx);
                            int stringNum = note.getString();
                            int fret = note.getValue();
                            int midi = track.getString(stringNum).getValue() + fret;
                            int stepIdx = ((midi % 12) + 12) % 12;
                            String pitch = PITCH_NAMES[stepIdx];
                            int octave = (midi / 12) - 1;

                            w.write("      <note>\n");
                            if (nIdx > 0) {
                                w.write("        <chord/>\n");
                            }
                            w.write("        <pitch><step>" + pitch.charAt(0) + "</step>");
                            if (pitch.length() > 1) {
                                w.write("<alter>1</alter>");
                            }
                            w.write("<octave>" + octave + "</octave></pitch>\n");
                            w.write("        <duration>" + durTicks + "</duration>\n");
                            w.write("        <voice>1</voice>\n");
                            w.write("        <type>" + noteType + "</type>\n");
                            w.write("        <notations><technical><string>" + stringNum + "</string><fret>"
                                    + fret + "</fret></technical></notations>\n");
                            w.write("      </note>\n");
                        }
                    }
                }
                w.write("    </measure>\n");
            }
            w.write("  </part>\n");
        }

        w.write("</score-partwise>\n");
        w.flush();
    }

    private static TGFileFormat detectFormatByName(TGFileFormatManager fm, String fileNameHint, boolean forRead) {
        if (fileNameHint == null) {
            return null;
        }
        int dot = fileNameHint.lastIndexOf('.');
        if (dot < 0 || dot == fileNameHint.length() - 1) {
            return null;
        }
        String ext = fileNameHint.substring(dot + 1).toLowerCase();
        return forRead ? fm.findReaderFileFormatByCode(ext) : fm.findWriterFileFormatByCode(ext);
    }

    private static String normalizeExtension(String formatCodeOrExtension) {
        if (formatCodeOrExtension == null) {
            return "tg";
        }
        String s = formatCodeOrExtension.trim().toLowerCase();
        if (s.startsWith(".")) {
            s = s.substring(1);
        }
        return s;
    }

    /**
     * Maps user facing extensions onto the format codes registered by the TuxGuitar plugins
     * (for example the ASCII writer is registered as "tab", not "txt").
     */
    private static String normalizeWriterAlias(String ext) {
        if ("txt".equals(ext) || "text".equals(ext) || "ascii".equals(ext)) {
            return "tab";
        }
        if ("midi".equals(ext)) {
            return "mid";
        }
        if ("tuxguitar".equals(ext)) {
            return "tg";
        }
        return ext;
    }

    private static String durationToMusicXmlType(int durationValue) {
        switch (durationValue) {
            case TGDuration.WHOLE:
                return "whole";
            case TGDuration.HALF:
                return "half";
            case TGDuration.QUARTER:
                return "quarter";
            case TGDuration.EIGHTH:
                return "eighth";
            case TGDuration.SIXTEENTH:
                return "16th";
            case TGDuration.THIRTY_SECOND:
                return "32nd";
            case TGDuration.SIXTY_FOURTH:
                return "64th";
            default:
                return "quarter";
        }
    }

    private static String escapeXml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
