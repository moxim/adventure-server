package com.pdg.adventure.model;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A colour of a running game, for its text (ink) or its background (paper): always a valid {@code #RRGGBB} in upper
 * case, so it can be written into CSS as it is. "No colour of its own" is {@code null} at run time and
 * {@link #DEFAULT} in the stored actions.
 * <p>
 * Only the hex value is ever stored; the names are a convenience of the editors and command lists.
 */
public record GameColour(String hex) implements Serializable {

    /** Stored by an action that goes back to the application's own colour. */
    public static final String DEFAULT = "DEFAULT";

    private static final Pattern HEX_NUMBER_PATTERN = Pattern.compile("#[0-9A-F]{6}");
    /** PAW's eight colours, in the Spectrum's order. */
    private static final Map<String, GameColour> BY_NAME = new LinkedHashMap<>();

    public static final GameColour BLACK = name("Black", "#000000");

    static {
        name("Blue", "#0000FF");
        name("Red", "#FF0000");
        name("Magenta", "#FF00FF");
        name("Green", "#00FF00");
        name("Cyan", "#00FFFF");
        name("Yellow", "#FFFF00");
    }

    public static final GameColour WHITE = name("White", "#FFFFFF");

    public GameColour {
        if (hex == null || !HEX_NUMBER_PATTERN.matcher(hex).matches()) {
            throw new IllegalArgumentException("Not a colour like #1A2B3C: " + hex);
        }
    }

    private static GameColour name(String aName, String aHex) {
        GameColour colour = new GameColour(aHex);
        BY_NAME.put(aName, colour);
        return colour;
    }

    public static List<GameColour> named() {
        return List.copyOf(BY_NAME.values());
    }

    /** The colour a name or six hex digits (with or without #, in any case) stand for; empty for anything else. */
    public static Optional<GameColour> parse(String aText) {
        if (aText == null) {
            return Optional.empty();
        }
        String text = aText.trim();
        for (Map.Entry<String, GameColour> entry : BY_NAME.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(text)) {
                return Optional.of(entry.getValue());
            }
        }
        String hex = (text.startsWith("#") ? text : "#" + text).toUpperCase(Locale.ROOT);
        return HEX_NUMBER_PATTERN.matcher(hex).matches() ? Optional.of(new GameColour(hex)) : Optional.empty();
    }

    /** A stored colour as command lists show it: RED, #1A2B3C, DEFAULT, or ? when none was chosen. */
    public static String describe(String aStoredColour) {
        if (aStoredColour == null) {
            return "?";
        }
        return parse(aStoredColour).map(colour -> colour.label().toUpperCase(Locale.ROOT)).orElse(aStoredColour);
    }

    /** The name, or the hex value of a colour without one. */
    public String label() {
        return BY_NAME.entrySet().stream()
                      .filter(entry -> entry.getValue().equals(this))
                      .map(Map.Entry::getKey)
                      .findFirst().orElse(hex);
    }

    /** Black or white, whichever is easier to read on this colour (the higher contrast ratio of the WCAG). */
    public GameColour readableInk() {
        double luminance = 0.2126 * linear(1) + 0.7152 * linear(3) + 0.0722 * linear(5);
        double contrastWithBlack = (luminance + 0.05) / 0.05;
        double contrastWithWhite = 1.05 / (luminance + 0.05);
        return contrastWithBlack >= contrastWithWhite ? BLACK : WHITE;
    }

    /** The two hex digits at the index as a linear sRGB value from 0 to 1. */
    private double linear(int anIndex) {
        double value = Integer.parseInt(hex.substring(anIndex, anIndex + 2), 16) / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /** The CSS class of a message written in this ink. */
    public String inkClass() {
        return "run-ink-" + hex.substring(1).toLowerCase(Locale.ROOT);
    }
}
