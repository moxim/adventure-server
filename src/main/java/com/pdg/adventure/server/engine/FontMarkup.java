package com.pdg.adventure.server.engine;

import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.GameColour;

/**
 * Carries a message's font from the engine to the run view inside the result text.
 * <p>
 * Actions don't print: each returns a result message, the messages of a command/chain are joined into one
 * string and printed once per turn. A message that has a font therefore wraps itself as
 * {@code START <font name> SEP <text> END}; {@code AdventureRunView} splits the turn's text back into one
 * message per font, and console output has the markers {@link #strip stripped}.
 * <p>
 * The markers are Unicode private-use characters on purpose: {@code Workflow} calls {@code String.trim()} on
 * joined result text, which would silently remove control characters (everything &lt;= U+0020) at the edges.
 * <p>
 * An Ink action travels the same way, but it has no end: {@code INK <#RRGGBB or DEFAULT> SEP} colours everything
 * after it until the next one. It is not visible text, so code that asks whether something was said must look at the
 * {@link #strip stripped} text.
 */
public final class FontMarkup {
    private static final char START = '';
    private static final char SEP = '';
    private static final char END = '';
    private static final char INK = '\uE003';
    private static final String MARKER_CHARS = "[" + START + SEP + END + INK + "]";
    private static final String FONT_HEADER = START + "[^" + SEP + END + "]*" + SEP;

    private static final Pattern INK_MARKER = Pattern.compile(INK + "([^" + START + SEP + END + INK + "]*)" + SEP);

    private static final Pattern INK_AT_THE_EDGES = Pattern.compile(
            "(?<before>(?:" + INK_MARKER + "\\s*)*)(?<text>.*?)(?<after>(?:\\s*" + INK_MARKER + ")*)", Pattern.DOTALL);

    private FontMarkup() {
    }

    /**
     * One run of text, the font it is shown in ({@link AdventureFont#DEFAULT} means "no override") and its ink (null
     * is the default ink).
     */
    public record Segment(String text, AdventureFont font, GameColour ink) {
        public Segment(String text, AdventureFont font) {
            this(text, font, null);
        }
    }

    /** What an Ink action puts into the text: from here on in this ink; null goes back to the default ink. */
    public static String inkMarker(GameColour anInk) {
        return INK + (anInk == null ? GameColour.DEFAULT : anInk.hex()) + SEP;
    }

    /**
     * Applies the frame to the text without the ink markers at its edges, which stay outside: the frame is in the ink
     * the text begins with, and an ink set at the end counts only for what follows the frame.
     */
    public static String frameInside(String aText, UnaryOperator<String> aFrame) {
        Matcher parts = INK_AT_THE_EDGES.matcher(aText);
        return parts.matches() ? parts.group("before") + aFrame.apply(parts.group("text")) + parts.group("after") : aFrame.apply(aText);
    }

    /** The ink in force at the end of the text: that of its last marker, or the one it started with. */
    public static GameColour inkAfter(String aText, GameColour aStartInk) {
        GameColour ink = aStartInk;
        if (aText != null) {
            Matcher marker = INK_MARKER.matcher(aText);
            while (marker.find()) {
                ink = inkNamed(marker.group(1));
            }
        }
        return ink;
    }

    /**
     * Wraps the text for the given font. {@link AdventureFont#DEFAULT} (or null) and blank text are returned as is,
     * so adventures without message fonts produce exactly the output they always did.
     */
    public static String wrap(String aText, AdventureFont aFont) {
        if (aFont == null || aFont == AdventureFont.DEFAULT || aText == null || aText.isBlank()) {
            return aText;
        }
        // an author's text must not be able to forge or break the markup
        return START + aFont.name() + SEP + aText.replaceAll(MARKER_CHARS, "") + END;
    }

    /** {@link #split(String, GameColour)} for a text that starts in the default ink. */
    public static List<Segment> split(String aText) {
        return split(aText, null);
    }

    /**
     * Splits a turn's text into its runs of one font and one ink, starting in {@code aStartInk}. Text without any
     * marker is one untouched {@code DEFAULT} segment. When markers are present, the line breaks around each run and
     * the white space around a change of ink are dropped (they only separated messages) and blank runs vanish. Marked
     * messages that follow each other in the same font and ink are one run, with whatever separated them. A
     * marker for the ink already in force ends nothing and vanishes with one separator. Malformed markup never throws and never leaves a marker in
     * the text.
     */
    public static List<Segment> split(String aText, GameColour aStartInk) {
        if (aText == null || aText.isBlank()) {
            return new ArrayList<>();
        }
        return new Splitter(aText, aStartInk).split();
    }

    /** One pass over a turn's text for {@link #split(String, GameColour)}. */
    private static final class Splitter {
        private final String text;
        private final Matcher inkMarker;
        private final List<Segment> segments = new ArrayList<>();
        /** The text outside any font since the last segment. */
        private final StringBuilder plain = new StringBuilder();
        /** The marked messages of one font and ink read so far; the next one may still belong to them. */
        private final StringBuilder fontRun = new StringBuilder();
        private AdventureFont fontOfRun;
        private GameColour ink;
        private boolean afterNewInk;
        private int position;

        private Splitter(String aText, GameColour aStartInk) {
            text = aText;
            inkMarker = INK_MARKER.matcher(aText);
            ink = aStartInk;
        }

        private List<Segment> split() {
            if (!containsMarker(text)) {
                segments.add(new Segment(text, AdventureFont.DEFAULT, ink));
                return segments;
            }
            while (position < text.length()) {
                readNext();
            }
            addFontRun();
            addSegment(segments, takePlainText(), AdventureFont.DEFAULT, ink);
            return segments;
        }

        private void readNext() {
            char c = text.charAt(position);
            if (c == START) {
                readFontRun();
            } else if (c == INK && inkMarker.region(position, text.length()).lookingAt()) {
                readInkMarker();
            } else {
                appendUnlessMarker(c, plain);
                position++;
            }
        }

        private void readFontRun() {
            int sep = text.indexOf(SEP, position + 1);
            if (sep < 0) {
                plain.append(text.substring(position + 1));   // no font header: show what follows as plain text
                position = text.length();
                return;
            }
            int end = text.indexOf(END, sep + 1);
            AdventureFont font = fontNamed(text.substring(position + 1, sep));
            String textBefore = takePlainText();
            if (font == fontOfRun && textBefore.isBlank()) {
                fontRun.append(textBefore);
            } else {
                addFontRun();
                addSegment(segments, textBefore, AdventureFont.DEFAULT, ink);
                fontOfRun = font;
            }
            afterNewInk = false;
            fontRun.append(findNextBodyOfText(text, end, sep));
            position = getNextPosition(text, end);
        }

        /** Ends the run of marked messages, if there is one. */
        private void addFontRun() {
            if (fontOfRun != null) {
                addSegment(segments, fontRun.toString(), fontOfRun, ink);
                fontRun.setLength(0);
                fontOfRun = null;
            }
        }

        private void readInkMarker() {
            GameColour newInk = inkNamed(inkMarker.group(1));
            if (Objects.equals(newInk, ink)) {
                position = endOfUselessMarker(text, inkMarker.end(), fontRun.toString() + plain);
                return;
            }
            addFontRun();
            addSegment(segments, takePlainText().stripTrailing(), AdventureFont.DEFAULT, ink);
            ink = newInk;
            afterNewInk = true;
            position = inkMarker.end();
        }

        /** Takes the text collected so far out of the builder, without its leading white space behind a new ink. */
        private String takePlainText() {
            String collected = plain.toString();
            plain.setLength(0);
            return afterNewInk ? collected.stripLeading() : collected;
        }
    }

    /**
     * Where the text goes on behind a marker that changes nothing. The engine separated the marker from both its
     * neighbours; one of the two separators goes with it, or an empty line or a leading space would stay behind.
     */
    private static int endOfUselessMarker(String aText, int aMarkerEnd, String aTextSoFar) {
        boolean isSeparatedBefore = aTextSoFar.isEmpty()
                                    || Character.isWhitespace(aTextSoFar.charAt(aTextSoFar.length() - 1));
        if (!isSeparatedBefore) {
            return aMarkerEnd;
        }
        if (aText.startsWith("\r\n", aMarkerEnd)) {
            return aMarkerEnd + 2;
        }
        boolean isSeparatedBehind = aText.startsWith("\n", aMarkerEnd) || aText.startsWith(" ", aMarkerEnd);
        return isSeparatedBehind ? aMarkerEnd + 1 : aMarkerEnd;
    }

    private static @NonNull String findNextBodyOfText(final String aText, final int end, final int sep) {
        return end < 0 ? aText.substring(sep + 1) : aText.substring(sep + 1, end);
    }

    private static int getNextPosition(final String aText, final int end) {
        return end < 0 ? aText.length() : end + 1;
    }

    private static void appendUnlessMarker(final char c, final StringBuilder plain) {
        if (c != SEP && c != END && c != INK) {
            plain.append(c);
        }
    }

    /** The text without any markup, for output that has no fonts and colours (the console). */
    public static String strip(String aText) {
        if (aText == null || !containsMarker(aText)) {
            return aText;
        }
        return INK_MARKER.matcher(aText).replaceAll("").replaceAll(FONT_HEADER, "").replaceAll(MARKER_CHARS, "");
    }

    private static boolean containsMarker(String aText) {
        return aText.indexOf(START) >= 0 || aText.indexOf(SEP) >= 0 || aText.indexOf(END) >= 0
               || aText.indexOf(INK) >= 0;
    }

    private static void addSegment(List<Segment> someSegments, String aText, AdventureFont aFont,
                                   GameColour anInk) {
        String text = trimLineBreaks(aText.replaceAll(MARKER_CHARS, ""));
        if (!text.isBlank()) {
            someSegments.add(new Segment(text, aFont, anInk));
        }
    }

    private static String trimLineBreaks(String aText) {
        int from = 0;
        int to = aText.length();
        while (from < to && (aText.charAt(from) == '\n' || aText.charAt(from) == '\r')) {
            from++;
        }
        while (to > from && (aText.charAt(to - 1) == '\n' || aText.charAt(to - 1) == '\r')) {
            to--;
        }
        return aText.substring(from, to);
    }

    /** The ink a marker names; null, the default ink, for DEFAULT and anything that is no colour. */
    private static GameColour inkNamed(String aName) {
        return GameColour.parse(aName).orElse(null);
    }

    private static AdventureFont fontNamed(String aName) {
        try {
            return AdventureFont.valueOf(aName);
        } catch (IllegalArgumentException _) {
            return AdventureFont.DEFAULT;   // e.g. a font retired after the message was written
        }
    }
}
