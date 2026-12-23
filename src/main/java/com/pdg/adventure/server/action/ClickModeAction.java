package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * Sets whether the game accepts clicks on the picture (see {@link ClickMode}). Tells nothing; the mode stays until
 * another ClickModeAction changes it.
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ClickModeAction extends AbstractAction {

    private final ClickMode mode;
    private final transient GameContext gameContext;

    public ClickModeAction(ClickMode aMode, GameContext aGameContext) {
        mode = aMode;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        gameContext.setClickMode(mode);
        return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
    }

    @Override
    public boolean isInformationalOnly() {
        return true;
    }
}
