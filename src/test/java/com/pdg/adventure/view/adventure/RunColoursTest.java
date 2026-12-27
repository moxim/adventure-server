package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.html.Div;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.GameColour;

class RunColoursTest {

    private static final String BODY_TEXT = "--lumo-body-text-color";
    private static final GameColour RED = new GameColour("#FF0000");
    private static final GameColour BLUE = new GameColour("#0000FF");
    private static final String RED_RULE =
            "vaadin-message .run-ink-ff0000 { color: #FF0000; }";

    private final Div playSection = new Div();
    private final Div messageList = new Div();
    private final RunColours colours = new RunColours(playSection, messageList);

    @Test
    void anInk_isAClassWithARule() {
        assertThat(colours.classOf(RED)).contains("run-ink-ff0000");
        assertThat(colours.styleElement().getText()).isEqualToIgnoringWhitespace(RED_RULE);
    }

    @Test
    void theSameInkTwice_hasOneRule() {
        colours.classOf(RED);
        colours.classOf(RED);

        assertThat(colours.styleElement().getText()).isEqualToIgnoringWhitespace(RED_RULE);
    }

    @Test
    void aSecondInk_keepsTheFirstRule() {
        colours.classOf(RED);
        colours.classOf(BLUE);

        assertThat(colours.styleElement().getText()).contains(RED_RULE).contains("vaadin-message .run-ink-0000ff {");
    }

    @Test
    void theDefaultInk_hasNeitherClassNorRule() {
        assertThat(colours.classOf(null)).isEmpty();
        assertThat(colours.styleElement().getText()).isEmpty();
    }

    @Test
    void aPaper_colours_thePlaySection_andMakesTheDefaultInkReadable() {
        colours.showPaper(BLUE);

        assertThat(playSection.getStyle().get("background-color")).isEqualTo("#0000FF");
        assertThat(messageList.getStyle().get(BODY_TEXT)).isEqualTo("#FFFFFF");
    }

    @Test
    void theDefaultPaper_leavesTheApplicationsColours() {
        colours.showPaper(BLUE);

        colours.showPaper(null);

        assertThat(playSection.getStyle().get("background-color")).isNull();
        assertThat(messageList.getStyle().get(BODY_TEXT)).isNull();
    }
}
