package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.VocabularyData;

class GameContextClickTest {

    private GameContext gameContext;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
    }

    @Test
    void isClickWithin_isFalseWithoutAClick() {
        assertThat(gameContext.isClickWithin(0, 0, 19, 19)).isFalse();
    }

    @Test
    void isClickWithin_isTrueForAnAreaThatHoldsTheCell_cornersIncluded() {
        gameContext.beginClick(3, 4);

        assertThat(gameContext.isClickWithin(3, 4, 3, 4)).isTrue();
        assertThat(gameContext.isClickWithin(3, 4, 6, 8)).isTrue();
        assertThat(gameContext.isClickWithin(1, 2, 3, 4)).isTrue();
        assertThat(gameContext.isClickWithin(1, 2, 6, 8)).isTrue();
    }

    @Test
    void isClickWithin_isFalseForAnAreaBesideTheCell_onEachSide() {
        gameContext.beginClick(3, 4);

        assertThat(gameContext.isClickWithin(4, 4, 6, 8)).isFalse();
        assertThat(gameContext.isClickWithin(0, 4, 2, 8)).isFalse();
        assertThat(gameContext.isClickWithin(3, 5, 6, 8)).isFalse();
        assertThat(gameContext.isClickWithin(3, 0, 6, 3)).isFalse();
    }

    @Test
    void isClickWithin_isFalseForAMissingCoordinateOrAReversedArea() {
        gameContext.beginClick(3, 4);

        assertThat(gameContext.isClickWithin(null, 4, 3, 4)).isFalse();
        assertThat(gameContext.isClickWithin(3, null, 3, 4)).isFalse();
        assertThat(gameContext.isClickWithin(3, 4, null, 4)).isFalse();
        assertThat(gameContext.isClickWithin(3, 4, 3, null)).isFalse();
        assertThat(gameContext.isClickWithin(6, 8, 1, 2)).isFalse();
    }

    @Test
    void beginClick_emptiesTheTypedFieldsThatWereSet() {
        gameContext.setCurrentVerb("take");
        gameContext.setCurrentAdjective("brass");
        gameContext.setCurrentNoun("lamp");
        gameContext.setCurrentPreposition("on");
        gameContext.setCurrentAdverb("slowly");
        gameContext.setCurrentNoun2("table");
        gameContext.setCurrentAdjective2("big");

        gameContext.beginClick(1, 1);

        assertThat(gameContext.getCurrentVerb()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentAdjective()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentNoun()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentPreposition()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentAdverb()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentNoun2()).isEqualTo(VocabularyData.EMPTY_STRING);
        assertThat(gameContext.getCurrentAdjective2()).isEqualTo(VocabularyData.EMPTY_STRING);
    }

    @Test
    void endClick_clearsTheClickAndTheHandledFlag() {
        gameContext.beginClick(3, 4);
        gameContext.markClickHandled();

        gameContext.endClick();

        assertThat(gameContext.isClickWithin(3, 4, 3, 4)).isFalse();
        assertThat(gameContext.isClickHandled()).isFalse();
    }

    @Test
    void beginClick_resetsTheHandledFlag() {
        gameContext.beginClick(3, 4);
        gameContext.markClickHandled();
        assertThat(gameContext.isClickHandled()).isTrue();

        gameContext.beginClick(5, 5);

        assertThat(gameContext.isClickHandled()).isFalse();
    }
}
