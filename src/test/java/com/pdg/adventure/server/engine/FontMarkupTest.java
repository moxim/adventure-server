package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.FontMarkup.Segment;

class FontMarkupTest {

    private static final String NL = System.lineSeparator();

    @Test
    void aMessageWithoutAFontIsLeftAlone() {
        assertThat(FontMarkup.wrap("hello", AdventureFont.DEFAULT)).isEqualTo("hello");
        assertThat(FontMarkup.wrap("hello", null)).isEqualTo("hello");
    }

    @Test
    void aBlankMessageIsNeverWrappedSoItStaysBlank() {
        assertThat(FontMarkup.wrap("", AdventureFont.CINZEL)).isEmpty();
        assertThat(FontMarkup.wrap("  \n ", AdventureFont.CINZEL)).isEqualTo("  \n ");
        assertThat(FontMarkup.wrap(null, AdventureFont.CINZEL)).isNull();
    }

    @Test
    void wrappedTextRoundTripsThroughSplit() {
        assertThat(FontMarkup.split(FontMarkup.wrap("the note", AdventureFont.SPECIAL_ELITE)))
                .containsExactly(new Segment("the note", AdventureFont.SPECIAL_ELITE));
    }

    @Test
    void textWithoutMarkersIsOneUntouchedDefaultSegment() {
        String text = "You see a key." + NL + "It is rusty." + NL;

        assertThat(FontMarkup.split(text)).containsExactly(new Segment(text, AdventureFont.DEFAULT));
    }

    @Test
    void blankOrMissingTextHasNoSegments() {
        assertThat(FontMarkup.split(null)).isEmpty();
        assertThat(FontMarkup.split("")).isEmpty();
        assertThat(FontMarkup.split("  " + NL)).isEmpty();
    }

    @Test
    void aMarkedMessageBetweenPlainLinesBecomesThreeSegments_theLineBreaksAreKept() {
        String text = "You enter the study." + NL + FontMarkup.wrap("Meet me at midnight.", AdventureFont.SPECIAL_ELITE)
                      + NL + "The clock ticks.";

        List<Segment> segments = FontMarkup.split(text);

        assertThat(segments).containsExactly(
                new Segment("You enter the study." + NL, AdventureFont.DEFAULT),
                new Segment("Meet me at midnight.", AdventureFont.SPECIAL_ELITE),
                new Segment(NL + "The clock ticks.", AdventureFont.DEFAULT));
    }

    private static String cinzel(String aText) {
        return FontMarkup.wrap(aText, AdventureFont.CINZEL);
    }

    private static Segment cinzelSegment(String aText) {
        return new Segment(aText, AdventureFont.CINZEL);
    }

    @Test
    void markedMessagesInARowWithTheSameFontAreOneSegmentWithTheirLineBreaks() {
        assertThat(FontMarkup.split("before" + NL + cinzel("Notes:") + NL + cinzel("- one") + NL + cinzel("- two") + NL
                                    + "after"))
                .containsExactly(new Segment("before" + NL, AdventureFont.DEFAULT),
                                 cinzelSegment("Notes:" + NL + "- one" + NL + "- two"),
                                 new Segment(NL + "after", AdventureFont.DEFAULT));
    }

    @Test
    void whatSeparatesMarkedMessagesOfTheSameFontIsKept() {
        assertThat(FontMarkup.split(cinzel("a ") + cinzel("b"))).containsExactly(cinzelSegment("a b"));
        assertThat(FontMarkup.split(cinzel("a\n") + cinzel("b"))).containsExactly(cinzelSegment("a\nb"));
        assertThat(FontMarkup.split(cinzel("a") + "\n\n" + cinzel("b"))).containsExactly(cinzelSegment("a\n\nb"));
    }

    @Test
    void markedMessagesInARowWithDifferentFontsStaySeparate() {
        assertThat(FontMarkup.split(cinzel("a") + NL + FontMarkup.wrap("b", AdventureFont.LORA)))
                .containsExactly(cinzelSegment("a" + NL), new Segment("b", AdventureFont.LORA));
    }

    @Test
    void aNewInkSeparatesMarkedMessagesOfTheSameFont_theInkInForceDoesNot() {
        assertThat(FontMarkup.split(cinzel("a") + "\n" + ink(RED) + cinzel("b")))
                .containsExactly(cinzelSegment("a\n"), new Segment("b", AdventureFont.CINZEL, RED));
        assertThat(FontMarkup.split(cinzel("a") + "\n" + ink(null) + cinzel("b")))
                .containsExactly(cinzelSegment("a\nb"));
        assertThat(FontMarkup.split(cinzel("a") + ink(null) + "\n" + cinzel("b")))
                .containsExactly(cinzelSegment("a\nb"));
    }

    @Test
    void markersSurviveTrimAndStripBecauseWorkflowTrimsJoinedResultText() {
        // Workflow.getExecutionResult(...) calls String.trim() on joined text, which removes every
        // character <= U+0020 at the edges - so the markers must not be control characters.
        String wrapped = FontMarkup.wrap("note", AdventureFont.CINZEL);

        assertThat(wrapped.trim()).isEqualTo(wrapped);
        assertThat(wrapped.strip()).isEqualTo(wrapped);
    }

    @Test
    void stripRemovesTheMarkersForPlainOutput() {
        String text = "before" + NL + FontMarkup.wrap("note", AdventureFont.CINZEL) + NL + "after";

        assertThat(FontMarkup.strip(text)).isEqualTo("before" + NL + "note" + NL + "after");
        assertThat(FontMarkup.strip("plain")).isEqualTo("plain");
        assertThat(FontMarkup.strip(null)).isNull();
    }

    @Test
    void markerCharactersInAuthorTextCannotForgeOrBreakMarkup() {
        String hostile = "aINTERbc";

        assertThat(FontMarkup.split(FontMarkup.wrap(hostile, AdventureFont.CINZEL)))
                .containsExactly(new Segment("aINTERbc", AdventureFont.CINZEL));
    }

    @Test
    void anUnknownFontNameFallsBackToTheDefaultFontButKeepsTheText() {
        String text = "NO_SUCH_FONTstill shown";

        assertThat(FontMarkup.split(text)).containsExactly(new Segment("still shown", AdventureFont.DEFAULT));
    }

    @Test
    void malformedMarkupNeverThrowsAndNeverLeaksMarkers() {
        for (String broken : List.of("CINZEL", "CINZELunterminated", "strayend")) {
            List<Segment> segments = FontMarkup.split(broken);

            assertThat(segments).extracting(Segment::text).isNotEmpty().allSatisfy(text ->
                    assertThat(text).doesNotContain("", "", ""));
        }
    }

    @Test
    void markersWithoutAnyTextYieldNoSegments() {
        assertThat(FontMarkup.split("\ue001\ue001")).isEmpty();
    }

    // --- ink: a marker that says "from here on in this colour" ---

    private static final GameColour RED = new GameColour("#FF0000");
    private static final GameColour BLUE = new GameColour("#0000FF");

    private static String ink(GameColour anInk) {
        return FontMarkup.inkMarker(anInk);
    }

    private static Segment plain(String aText, GameColour anInk) {
        return new Segment(aText, AdventureFont.DEFAULT, anInk);
    }

    @Test
    void aNewInk_startsASegment() {
        assertThat(FontMarkup.split("a\n" + ink(RED) + "b")).containsExactly(plain("a\n", null), plain("b", RED));
    }

    @Test
    void theStartInk_countsUntilAMarker() {
        assertThat(FontMarkup.split("a", RED)).containsExactly(plain("a", RED));
        assertThat(FontMarkup.split("a" + ink(BLUE) + "b", RED)).containsExactly(plain("a", RED), plain("b", BLUE));
    }

    @Test
    void theSameInkAgain_startsNoSegment() {
        assertThat(FontMarkup.split("a\n" + ink(RED) + "b", RED)).containsExactly(plain("a\nb", RED));
    }

    @Test
    void backToDefault() {
        assertThat(FontMarkup.split(ink(null) + "a", RED)).containsExactly(plain("a", null));
    }

    @Test
    void fontAndInk_together() {
        assertThat(FontMarkup.split(ink(RED) + FontMarkup.wrap("a", AdventureFont.CINZEL) + "\nb"))
                .containsExactly(new Segment("a", AdventureFont.CINZEL, RED), plain("\nb", RED));
    }

    @Test
    void aNewInk_dropsOneOfTheSeparatorsAroundIt() {
        assertThat(FontMarkup.split("a " + ink(RED) + " b")).containsExactly(plain("a ", null), plain("b", RED));
        assertThat(FontMarkup.split("a" + NL + ink(RED) + NL + "b")).containsExactly(plain("a" + NL, null), plain("b", RED));
        assertThat(FontMarkup.split("a" + ink(RED) + "b")).containsExactly(plain("a", null), plain("b", RED));
        assertThat(FontMarkup.split("a\n" + ink(RED) + "\n" + ink(BLUE) + "\nb"))
                .containsExactly(plain("a\n", null), plain("b", BLUE));
    }

    @Test
    void aMarkerAlone_hasNoSegments_butChangesTheInk() {
        assertThat(FontMarkup.split(ink(RED))).isEmpty();
        assertThat(FontMarkup.inkAfter(ink(RED), null)).isEqualTo(RED);
    }

    @Test
    void inkAfter_isTheLastMarkersInk_orTheStartInk() {
        assertThat(FontMarkup.inkAfter(ink(RED) + "a" + ink(BLUE), null)).isEqualTo(BLUE);
        assertThat(FontMarkup.inkAfter(ink(RED) + "a" + ink(null), BLUE)).isNull();
        assertThat(FontMarkup.inkAfter("a", RED)).isEqualTo(RED);
        assertThat(FontMarkup.inkAfter(null, RED)).isEqualTo(RED);
    }

    @Test
    void strip_removesInkMarkers() {
        assertThat(FontMarkup.strip("a" + ink(RED) + "b" + ink(null))).isEqualTo("ab");
        assertThat(FontMarkup.strip(ink(RED))).isEmpty();
    }

    @Test
    void aBrokenInkMarker_leavesNoTrace() {
        for (String text : List.of("a\uE003nonsense\uE001b", "a\uE003b", "a\uE003", "\uE003\uE001a")) {
            assertThat(FontMarkup.split(text, RED)).isNotEmpty()
                                                   .noneMatch(segment -> segment.text().matches("(?s).*[\uE000-\uE003].*"));
            assertThat(FontMarkup.strip(text)).doesNotContainPattern("[\uE000-\uE003]");
        }
        assertThat(FontMarkup.split("a\uE003nonsense\uE001b", RED)).containsExactly(plain("a", RED), plain("b", null));
    }

    @Test
    void aFontedText_cannotForgeAnInk() {
        assertThat(FontMarkup.split(FontMarkup.wrap("a" + ink(RED) + "b", AdventureFont.CINZEL)))
                .extracting(Segment::ink).containsOnlyNulls();
    }

    @Test
    void theInkInForce_leavesNoEmptyLineOrLeadingSpaceBehind() {
        assertThat(FontMarkup.split("a\n" + ink(RED) + "\nb", RED)).containsExactly(plain("a\nb", RED));
        assertThat(FontMarkup.split("a\n" + ink(RED) + " b", RED)).containsExactly(plain("a\nb", RED));
        assertThat(FontMarkup.split(ink(RED) + " b", RED)).containsExactly(plain("b", RED));
        assertThat(FontMarkup.split("a" + ink(RED) + " b", RED)).containsExactly(plain("a b", RED));
        assertThat(FontMarkup.split("a" + NL + ink(RED) + NL + NL + "b", RED))
                .containsExactly(plain("a" + NL + NL + "b", RED));
    }
}
