package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.dom.Element;

import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.pdg.adventure.model.GameColour;

/**
 * Shows a game's ink and paper on the play screen. A piece of text carries a CSS class and no style of its own, so every ink
 * used gets a class and a rule in a style element the view holds. Only {@link GameColour}s, which are always valid, get
 * into the CSS.
 */
class RunColours implements Serializable {
    private static final String BODY_TEXT_COLOUR = "--lumo-body-text-color";
    private static final String BACKGROUND_COLOUR = "background-color";

    private final Component playSection;
    private final Component messageList;
    private final Element style = new Element("style");
    private final Set<GameColour> inks = new LinkedHashSet<>();

    /**
     * @param aPlaySection what the paper lies behind: the picture and the text
     * @param aMessageList the text
     */
    RunColours(Component aPlaySection, Component aMessageList) {
        playSection = aPlaySection;
        messageList = aMessageList;
    }

    /** Holds the rules of the inks; the view must contain it. */
    Element styleElement() {
        return style;
    }

    /** The CSS class of text in this ink, with its rule in place; none for null, the default ink, which follows the paper. */
    Optional<String> classOf(GameColour anInk) {
        if (anInk == null) {
            return Optional.empty();
        }
        if (inks.add(anInk)) {
            style.setText(inks.stream().map(RunColours::rule).collect(Collectors.joining("\n")));
        }
        return Optional.of(anInk.inkClass());
    }

    private static String rule(GameColour anInk) {
        return "vaadin-message .%s { color: %s; }".formatted(anInk.inkClass(), anInk.hex());
    }

    /**
     * Lays this paper behind the picture and the text; text in the default ink becomes black or white, whichever is
     * easier to read on it. Null goes back to the application's colours.
     */
    void showPaper(GameColour aPaper) {
        playSection.getStyle().set(BACKGROUND_COLOUR, aPaper == null ? null : aPaper.hex());
        messageList.getStyle().set(BODY_TEXT_COLOUR, aPaper == null ? null : aPaper.readableInk().hex());
    }
}
