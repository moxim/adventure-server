package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.PictureOverlayData;

class GameContextOverlayTest {

    private GameContext gameContext;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setCurrentPictureId("room");
    }

    @Test
    void overlaysOnDifferentCells_stackOldestFirst() {
        gameContext.showOverlay(1, 1, 1, 1, "a");
        gameContext.showOverlay(2, 1, 1, 1, "b");

        assertThat(gameContext.getOverlays())
                .containsExactly(new PictureOverlayData(1, 1, 1, 1, "a"), new PictureOverlayData(2, 1, 1, 1, "b"));
    }

    @Test
    void anOverlayOnTheSameArea_replacesTheOldOneAndGoesOnTop() {
        gameContext.showOverlay(1, 1, 2, 3, "a");
        gameContext.showOverlay(5, 5, 1, 1, "b");
        gameContext.showOverlay(1, 1, 2, 3, "c");

        assertThat(gameContext.getOverlays())
                .containsExactly(new PictureOverlayData(5, 5, 1, 1, "b"), new PictureOverlayData(1, 1, 2, 3, "c"));
    }

    @Test
    void overlaysOfDifferentSizeFromTheSameCorner_stack() {
        gameContext.showOverlay(1, 1, 4, 4, "a");
        gameContext.showOverlay(1, 1, 1, 1, "b");

        assertThat(gameContext.getOverlays()).hasSize(2);
    }

    @Test
    void showingAnotherPicture_clearsTheOverlays() {
        gameContext.showOverlay(1, 1, 1, 1, "a");

        gameContext.setCurrentPictureId("cellar");

        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void showingThePictureAlreadyOnShow_keepsTheOverlays() {
        gameContext.showOverlay(1, 1, 1, 1, "a");

        gameContext.setCurrentPictureId("room");

        assertThat(gameContext.getOverlays()).hasSize(1);
    }

    @Test
    void clearingThePicture_clearsTheOverlays() {
        gameContext.showOverlay(1, 1, 1, 1, "a");

        gameContext.setCurrentPictureId(null);

        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void clearOverlays_removesThemAll() {
        gameContext.showOverlay(1, 1, 1, 1, "a");
        gameContext.showOverlay(2, 1, 1, 1, "b");

        gameContext.clearOverlays();

        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void getOverlays_returnsACopy() {
        gameContext.showOverlay(1, 1, 1, 1, "a");

        gameContext.getOverlays().clear();

        assertThat(gameContext.getOverlays()).hasSize(1);
    }

    @Test
    void anOverlayOnTheLastCellOfTheGrid_isKept() {
        gameContext.showOverlay(19, 19, 1, 1, "a");
        gameContext.showOverlay(10, 0, 1, 1, "b");

        assertThat(gameContext.getOverlays()).containsExactly(new PictureOverlayData(19, 19, 1, 1, "a"),
                                                              new PictureOverlayData(10, 0, 1, 1, "b"));
    }

    @Test
    void anOverlayReachingTheEdgeOfTheGrid_isKept() {
        gameContext.showOverlay(16, 15, 4, 5, "a");
        gameContext.showOverlay(0, 0, 20, 20, "b");

        assertThat(gameContext.getOverlays()).hasSize(2);
    }

    @ParameterizedTest
    @CsvSource({"20,0,1,1", "0,20,1,1", "-1,0,1,1", "0,-1,1,1", "16,0,5,1", "0,16,1,5", "0,0,21,1", "0,0,1,21",
                "0,0,-1,1", "0,0,1,-1", "20,0,0,1", "1,1,2147483647,1", "1,1,1,2147483647"})
    void anAreaOutsideTheGrid_isIgnored(int x, int y, int width, int height) {
        gameContext.showOverlay(x, y, width, height, "a");

        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void anOverlayWithoutAnArea_changesNothing() {
        gameContext.showOverlay(1, 1, 1, 1, "a");

        gameContext.showOverlay(1, 1, 0, 1, "b");
        gameContext.showOverlay(1, 1, 1, 0, "b");
        gameContext.showOverlay(1, 1, null, 1, "b");
        gameContext.showOverlay(1, 1, 1, null, "b");

        assertThat(gameContext.getOverlays()).containsExactly(new PictureOverlayData(1, 1, 1, 1, "a"));
    }
}
