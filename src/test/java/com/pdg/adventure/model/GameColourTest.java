package com.pdg.adventure.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class GameColourTest {

    @ParameterizedTest
    @ValueSource(strings = {"red", " Red ", "RED", "#ff0000", "FF0000", "#FF0000"})
    void parse_acceptsNamesAndHex(String aText) {
        assertThat(GameColour.parse(aText)).contains(new GameColour("#FF0000"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "DEFAULT", "#FFF", "#GG0000", "16711680", "##FF0000",
                            "red; background:url(x)", "#FF0000;"})
    void parse_refusesEverythingElse(String aText) {
        assertThat(GameColour.parse(aText)).isEmpty();
    }

    @Test
    void named_hasPawsEightColoursInOrder() {
        assertThat(GameColour.named()).extracting(GameColour::label)
                .containsExactly("Black", "Blue", "Red", "Magenta", "Green", "Cyan", "Yellow", "White");
        assertThat(GameColour.named()).extracting(GameColour::hex)
                .containsExactly("#000000", "#0000FF", "#FF0000", "#FF00FF", "#00FF00", "#00FFFF", "#FFFF00",
                                 "#FFFFFF");
    }

    @Test
    void label_isTheNameIfThereIsOne() {
        assertThat(new GameColour("#FF0000").label()).isEqualTo("Red");
        assertThat(new GameColour("#1A2B3C").label()).isEqualTo("#1A2B3C");
    }

    @ParameterizedTest
    @CsvSource({"Black, White", "Blue, White", "Red, Black", "Magenta, Black", "Green, Black", "Cyan, Black",
                "Yellow, Black", "White, Black", "#1A2B3C, White"})
    void readableInk_isBlackOrWhite_whicheverContrastsMore(String aPaper, String anInk) {
        assertThat(GameColour.parse(aPaper).orElseThrow().readableInk().label()).isEqualTo(anInk);
    }

    @Test
    void inkClass_isLowerCase() {
        assertThat(new GameColour("#FF0000").inkClass()).isEqualTo("run-ink-ff0000");
    }

    @Test
    void describe_isWhatCommandListsShow() {
        assertThat(GameColour.describe(null)).isEqualTo("?");
        assertThat(GameColour.describe("DEFAULT")).isEqualTo("DEFAULT");
        assertThat(GameColour.describe("#FF0000")).isEqualTo("RED");
        assertThat(GameColour.describe("#1A2B3C")).isEqualTo("#1A2B3C");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"red", "#ff0000", "FF0000"})
    void constructor_refusesAnInvalidHex(String aHex) {
        assertThatIllegalArgumentException().isThrownBy(() -> new GameColour(aHex));
    }
}
