package com.chordcraft.android.canvas;

import app.tuxguitar.graphics.control.TGLayoutStyles;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.resource.UIFontModel;

/**
 * macOS Frosted Glass Dark color and spacing styles for {@link ScoreCanvasView}.
 * <ul>
 *   <li>Canvas background: {@code #1C1C1E}</li>
 *   <li>Measure band surface: {@code #2C2C2E}</li>
 *   <li>Staff / tab lines: {@code rgba(255, 255, 255, 0.16)}</li>
 *   <li>Notation / tab numerals: {@code rgba(255, 255, 255, 0.92)}</li>
 *   <li>Active caret: {@code #0A84FF}</li>
 *   <li>Playing beat highlight: {@code #30D158}</li>
 *   <li>Markers &amp; measure numbers: {@code #FF9F0A}</li>
 * </ul>
 */
public class DarkScoreStyles extends TGLayoutStyles {

    public static final int COLOR_BG_HEX = 0xFF1C1C1E;
    public static final int COLOR_MEASURE_BAND_HEX = 0xFF2C2C2E;
    public static final int COLOR_MEASURE_BORDER_HEX = 0x14FFFFFF;
    public static final int COLOR_STAFF_LINE_HEX = 0x29FFFFFF;
    public static final int COLOR_NOTATION_HEX = 0xEBFFFFFF;
    public static final int COLOR_CARET_BLUE_HEX = 0xFF0A84FF;
    public static final int COLOR_CARET_BLUE_FILL_HEX = 0x330A84FF;
    public static final int COLOR_PLAY_GREEN_HEX = 0xFF30D158;
    public static final int COLOR_PLAY_GREEN_FILL_HEX = 0x2930D158;
    public static final int COLOR_MARKER_ORANGE_HEX = 0xFFFF9F0A;
    public static final int COLOR_INVALID_RED_HEX = 0xFFFF453A;
    public static final int COLOR_PILL_BG_HEX = 0xCC1C1C1E;
    public static final int COLOR_PILL_BORDER_HEX = 0x1FFFFFFF;
    public static final int COLOR_SECONDARY_TEXT_HEX = 0x99FFFFFF;

    public DarkScoreStyles() {
        this.setBufferEnabled(false);
        this.setTabNotePathRendererEnabled(false);

        this.setTrackSpacing(14f);
        this.setFirstTrackSpacing(18f);
        this.setFirstMeasureSpacing(10f);

        this.setStringSpacing(11f);
        this.setScoreLineSpacing(8.5f);

        this.setMinBufferSeparator(20f);
        this.setMinTopSpacing(12f);
        this.setMinScoreTabSpacing(10f);

        this.setFirstNoteSpacing(10f);
        this.setMeasureLeftSpacing(15f);
        this.setMeasureRightSpacing(15f);
        this.setClefSpacing(30f);
        this.setKeySignatureSpacing(15f);
        this.setTimeSignatureSpacing(15f);

        this.setChordFretIndexSpacing(8f);
        this.setChordStringSpacing(5f);
        this.setChordFretSpacing(6f);
        this.setChordNoteSize(4f);
        this.setChordLineWidth(0f);
        this.setRepeatEndingSpacing(20f);
        this.setTextSpacing(15f);
        this.setMarkerSpacing(15f);
        this.setLoopMarkerSpacing(6f);
        this.setDivisionTypeSpacing(10f);
        this.setPickStrokeSpacing(8f);
        this.setBendSpacing(8f);
        this.setEffectSpacing(8f);

        this.setLineWidths(new float[] {0f, 1f, 2f, 3f, 4f, 5f});
        // Eighth-note spacing drives how wide a 4/4 measure gets. The original TuxGuitar
        // desktop values (32/26/22/20/19/18) produce ~600px measures at density 3, which is
        // wider than half a 1080p phone screen - the score ended up one measure per line and
        // overflowed horizontally at zoom > 1.2. Scaled to ~75% so two measures fit a line
        // and pinch-zoom has room to breathe.
        this.setDurationWidths(new float[] {26f, 21f, 17f, 15f, 14f, 13f});

        this.setDefaultFont(new UIFontModel("sans-serif", 8f, false, false));
        this.setNoteFont(new UIFontModel("monospace", 9.5f, true, false));
        this.setLyricFont(new UIFontModel("sans-serif", 8f, false, false));
        this.setTextFont(new UIFontModel("sans-serif", 8f, false, false));
        this.setMarkerFont(new UIFontModel("sans-serif", 8.5f, true, false));
        this.setGraceFont(new UIFontModel("monospace", 6.5f, false, false));
        this.setChordFont(new UIFontModel("sans-serif", 8.5f, true, false));
        this.setChordFretFont(new UIFontModel("monospace", 8f, false, false));

        // rgba(255, 255, 255, 0.92) over #1c1c1e -> (237, 237, 238)
        UIColorModel notationColor = new UIColorModel(237, 237, 238);
        // #2c2c2e measure band surface so tab numeral cutouts blend into measure bands
        UIColorModel measureBandColor = new UIColorModel(44, 44, 46);
        // Subtle green-tinted surface for playing measure
        UIColorModel playingBgColor = new UIColorModel(38, 54, 44);
        // rgba(255, 255, 255, 0.16) over #2c2c2e -> (78, 78, 80)
        UIColorModel staffLineColor = new UIColorModel(78, 78, 80);

        this.setForegroundColor(notationColor);
        this.setBackgroundColor(measureBandColor);
        this.setBackgroundColorPlaying(playingBgColor);
        this.setLineColor(staffLineColor);
        this.setLineColorInvalid(new UIColorModel(255, 69, 58)); // #ff453a
        this.setScoreNoteColor(notationColor);
        this.setTabNoteColor(notationColor);
        this.setPlayNoteColor(new UIColorModel(48, 209, 88));     // #30d158
        this.setSelectionColor(new UIColorModel(10, 132, 255));   // #0a84ff
        this.setLoopSMarkerColor(new UIColorModel(255, 159, 10)); // #ff9f0a
        this.setLoopEMarkerColor(new UIColorModel(255, 159, 10)); // #ff9f0a
        this.setMeasureNumberColor(new UIColorModel(255, 159, 10)); // #ff9f0a
    }
}
