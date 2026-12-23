package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.messages.MessageListItem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.GameColour;

class RunColoursTest {

    private static final String BODY_TEXT = "--lumo-body-text-color";
    private static final GameColour RED = new GameColour("#FF0000");
    private static final GameColour BLUE = new GameColour("#0000FF");
    private static final String RED_RULE =
            "vaadin-message.run-ink-ff0000 { color: #FF0000; --lumo-body-text-color: #FF0000; }";

    private final Div playSection = new Div();
    private final Div messageList = new Div();
    private final RunColours colours = new RunColours(playSection, messageList);

    private MessageListItem coloured(GameColour anInk) {
        MessageListItem item = new MessageListItem("text");
        colours.colour(item, anInk);
        return item;
    }

    @Test
    void anInk_isAClassWithARule() {
        assertThat(coloured(RED).hasClassName("run-ink-ff0000")).isTrue();
        assertThat(colours.styleElement().getText()).isEqualToIgnoringWhitespace(RED_RULE);
    }

    @Test
    void theSameInkTwice_hasOneRule() {
        coloured(RED);
        coloured(RED);

        assertThat(colours.styleElement().getText()).isEqualToIgnoringWhitespace(RED_RULE);
    }

    @Test
    void aSecondInk_keepsTheFirstRule() {
        coloured(RED);
        coloured(BLUE);

        assertThat(colours.styleElement().getText()).contains(RED_RULE).contains("vaadin-message.run-ink-0000ff {");
    }

    @Test
    void theDefaultInk_hasNeitherClassNorRule() {
        coloured(null);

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
