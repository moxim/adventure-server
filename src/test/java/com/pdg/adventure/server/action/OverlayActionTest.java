package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.PictureOverlayData;
import com.pdg.adventure.server.engine.GameContext;

class OverlayActionTest {

    private final GameContext gameContext = new GameContext();

    @Test
    void execute_withAPictureOnShow_laysTheOverlayOverTheArea() {
        gameContext.setCurrentPictureId("door-closed");

        ExecutionResult result = new OverlayAction(3, 4, 2, 5, "door-open", gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(gameContext.getOverlays()).containsExactly(new PictureOverlayData(3, 4, 2, 5, "door-open"));
    }

    @Test
    void execute_withNoPictureOnShow_doesNothingAndSucceeds() {
        ExecutionResult result = new OverlayAction(3, 4, 1, 1, "door-open", gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void execute_withAnAreaOutsideTheGridOrMissingData_doesNothingAndSucceeds() {
        gameContext.setCurrentPictureId("door-closed");

        for (OverlayAction action : new OverlayAction[] {
                new OverlayAction(-1, 4, 1, 1, "p", gameContext), new OverlayAction(20, 4, 1, 1, "p", gameContext),
                new OverlayAction(3, -1, 1, 1, "p", gameContext), new OverlayAction(3, 20, 1, 1, "p", gameContext),
                new OverlayAction(16, 4, 5, 1, "p", gameContext),
                new OverlayAction(null, 4, 1, 1, "p", gameContext),
                new OverlayAction(3, null, 1, 1, "p", gameContext),
                new OverlayAction(3, 4, null, 1, "p", gameContext),
                new OverlayAction(3, 4, 1, null, "p", gameContext),
                new OverlayAction(3, 4, 1, 1, null, gameContext)}) {
            assertThat(action.execute().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        }
        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void isInformationalOnly_isTrue() {
        assertThat(new OverlayAction(0, 0, 1, 1, "p", gameContext).isInformationalOnly()).isTrue();
    }
}
