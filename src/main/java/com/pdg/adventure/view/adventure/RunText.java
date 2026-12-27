package com.pdg.adventure.view.adventure;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.FontMarkup;

/**
 * Turns the segments of a turn into the content of one message, each segment in its own font and ink.
 * <p>
 * Only a message list in Markdown mode shows styled text inside a message. The whole message is therefore a single HTML
 * block without a line break in its source: Markdown passes such a block through as it is, so nothing in a game's or a
 * player's text can act as Markdown, and escaping the text for HTML is enough. The CSS class {@value #TEXT_CLASS} keeps
 * line breaks and spaces.
 */
final class RunText {
    static final String TEXT_CLASS = "run-text";

    private RunText() {
    }

    /** @param aClassOfInk the CSS class for an ink, if it needs one */
    static String toHtml(List<FontMarkup.Segment> someSegments,
                         Function<GameColour, Optional<String>> aClassOfInk) {
        return someSegments.stream().map(segment -> toHtml(segment, aClassOfInk))
                           .collect(Collectors.joining("", "<div class=\"" + TEXT_CLASS + "\">", "</div>"));
    }

    private static String toHtml(FontMarkup.Segment aSegment,
                                 Function<GameColour, Optional<String>> aClassOfInk) {
        String text = escape(aSegment.text());
        String classes = Stream.concat(aSegment.font().cssClassName().stream(), aClassOfInk.apply(aSegment.ink()).stream())
                               .collect(Collectors.joining(" "));
        return classes.isEmpty() ? text : "<span class=\"%s\">%s</span>".formatted(classes, text);
    }

    private static String escape(String aText) {
        return aText.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    .replace("\r\n", "\n").replace("\r", "\n").replace("\n", "&#10;");
    }
}
