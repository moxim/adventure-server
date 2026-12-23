package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.GameContext;

class PaperActionTest {

    private static final GameColour BLUE = new GameColour("#0000FF");

    private final GameContext gameContext = new GameContext();

    @Test
    void execute_setsThePaper_withoutAnyText() {
        ExecutionResult result = new PaperAction(BLUE, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEmpty();
        assertThat(gameContext.getPaper()).isEqualTo(BLUE);
    }

    @Test
    void withNull_goesBackToDefault() {
        gameContext.setPaper(BLUE);

        new PaperAction(null, gameContext).execute();

        assertThat(gameContext.getPaper()).isNull();
    }

    @Test
    void countsAsInformationalOnly() {
        assertThat(new PaperAction(BLUE, gameContext).isInformationalOnly()).isTrue();
    }

    @Test
    void aGameContext_startsWithTheDefaultPaper() {
        assertThat(gameContext.getPaper()).isNull();
    }
}
