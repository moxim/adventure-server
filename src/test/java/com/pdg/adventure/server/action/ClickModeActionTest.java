package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.server.engine.GameContext;

class ClickModeActionTest {

    private final GameContext gameContext = new GameContext();

    @Test
    void aGameContext_startsWithClicksOff() {
        assertThat(gameContext.getClickMode()).isEqualTo(ClickMode.OFF);
    }

    @Test
    void execute_setsTheModeOnTheGameContext_withoutAnyText() {
        ExecutionResult result = new ClickModeAction(ClickMode.ON, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEmpty();
        assertThat(gameContext.getClickMode()).isEqualTo(ClickMode.ON);
    }

    @Test
    void execute_canSwitchBack() {
        new ClickModeAction(ClickMode.ON, gameContext).execute();
        new ClickModeAction(ClickMode.OFF, gameContext).execute();

        assertThat(gameContext.getClickMode()).isEqualTo(ClickMode.OFF);
    }

    @Test
    void isInformationalOnly_becauseItNeverTellsAnything() {
        assertThat(new ClickModeAction(ClickMode.ON, gameContext).isInformationalOnly()).isTrue();
    }
}
