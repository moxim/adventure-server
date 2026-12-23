package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.FontMarkup;
import com.pdg.adventure.server.engine.GameContext;

class InkActionTest {

    private static final GameColour RED = new GameColour("#FF0000");

    private final GameContext gameContext = new GameContext();

    @Test
    void execute_setsTheInk_andReturnsItsMarker() {
        ExecutionResult result = new InkAction(RED, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEqualTo(FontMarkup.inkMarker(RED));
        assertThat(gameContext.getInk()).isEqualTo(RED);
    }

    @Test
    void withNull_goesBackToDefault() {
        gameContext.setInk(RED);

        ExecutionResult result = new InkAction(null, gameContext).execute();

        assertThat(result.getResultMessage()).isEqualTo(FontMarkup.inkMarker(null));
        assertThat(gameContext.getInk()).isNull();
    }

    @Test
    void addsNoLineBreakOfItsOwn_andCountsAsInformationalOnly() {
        InkAction action = new InkAction(RED, gameContext);

        assertThat(action.continuesLine()).isTrue();
        assertThat(action.isInformationalOnly()).isTrue();
    }

    @Test
    void aGameContext_startsWithTheDefaultInk() {
        assertThat(gameContext.getInk()).isNull();
    }
}
