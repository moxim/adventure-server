package com.pdg.adventure.server.condition;

import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * PAW's TIMEOUT: succeeds only while GameLoop runs Workflow II because the player did nothing in time (see
 * {@link GameContext#isTimeout()}), so a Workflow II entry can tell such a run from a typed turn or a click.
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TimeoutCondition extends AbstractCondition {

    private final transient GameContext gameContext;

    public TimeoutCondition(GameContext aGameContext) {
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (gameContext.isTimeout()) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        // No failure message: on every typed turn this just means the entry is not meant.
        return result;
    }
}
