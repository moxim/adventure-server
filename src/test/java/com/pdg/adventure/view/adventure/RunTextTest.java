package com.pdg.adventure.view.adventure;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.FontMarkup.Segment;

class RunTextTest {

    private static final GameColour RED = new GameColour("#FF0000");

    private static String html(Segment... someSegments) {
        return RunText.toHtml(List.of(someSegments), ink -> Optional.ofNullable(ink).map(GameColour::inkClass));
    }

    @Test
    void plainText_hasNoStyleOfItsOwn() {
        assertThat(html(new Segment("A cave.", AdventureFont.DEFAULT))).isEqualTo("<div class=\"run-text\">A cave.</div>");
    }

    @Test
    void eachSegment_carriesItsFontAndInk() {
        assertThat(html(new Segment("a", AdventureFont.CAVEAT, RED), new Segment("b", AdventureFont.DEFAULT, RED),
                        new Segment("c", AdventureFont.CAVEAT)))
                .isEqualTo("<div class=\"run-text\"><span class=\"run-font-caveat run-ink-ff0000\">a</span>"
                           + "<span class=\"run-ink-ff0000\">b</span><span class=\"run-font-caveat\">c</span></div>");
    }

    @Test
    void text_cannotActAsHtml() {
        assertThat(html(new Segment("<img src=x onerror=alert(1)> &lt;", AdventureFont.DEFAULT)))
                .isEqualTo("<div class=\"run-text\">&lt;img src=x onerror=alert(1)&gt; &amp;lt;</div>");
    }

    @Test
    void theSource_hasNoLineBreak_becauseAnEmptyLineWouldEndTheHtmlBlock() {
        assertThat(html(new Segment("a\r\n\r\n- *b*\n\rc", AdventureFont.DEFAULT)))
                .isEqualTo("<div class=\"run-text\">a&#10;&#10;- *b*&#10;&#10;c</div>");
    }
}
