package com.pdg.adventure.server.condition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;

class TimeoutConditionTest {

    private final GameContext gameContext = new GameContext();
    private final TimeoutCondition condition = new TimeoutCondition(gameContext);

    @Test
    void check_outsideATimeout_failsWithoutAMessage() {
        ExecutionResult result = condition.check();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEmpty();
    }

    @Test
    void check_succeedsOnlyWhileTheTimeoutRuns() {
        gameContext.beginTimeout();
        assertThat(condition.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);

        gameContext.endTimeout();
        assertThat(condition.check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    }
}
