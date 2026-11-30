package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.InputTimeout;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.VariableProvider;

/**
 * PAW's TIME: from now on the game moves on by itself when the player does nothing for {@code seconds} seconds; 0
 * switches that off. The settings are kept in two variables, so they are saved with the game. Tells nothing and always
 * succeeds; a missing or out-of-range duration changes nothing.
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TimeAction extends AbstractAction {

    private final Integer seconds;
    private final boolean onlyWhileNothingTyped;
    private final transient VariableProvider variableProvider;

    public TimeAction(Integer aSeconds, boolean anOnlyWhileNothingTyped, VariableProvider aVariableProvider) {
        seconds = aSeconds;
        onlyWhileNothingTyped = anOnlyWhileNothingTyped;
        variableProvider = aVariableProvider;
    }

    @Override
    public ExecutionResult execute() {
        if (seconds != null && seconds >= 0 && seconds <= InputTimeout.MAX_SECONDS) {
            variableProvider.set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, seconds);
            variableProvider.set(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, onlyWhileNothingTyped ? 1 : 0);
        }
        return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
    }
}
