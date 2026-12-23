package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.FontMarkup;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * PAW's INK: everything the game writes from now on is in this colour; null goes back to the default ink. The change
 * stands in the turn's text as a marker (see {@link FontMarkup}), so text of the same turn before it keeps its colour.
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class InkAction extends AbstractAction {

    private final GameColour ink;
    private final transient GameContext gameContext;

    public InkAction(GameColour anInk, GameContext aGameContext) {
        ink = anInk;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        gameContext.setInk(ink);
        return new CommandExecutionResult(ExecutionResult.State.SUCCESS, FontMarkup.inkMarker(ink));
    }

    /** The marker is no line of its own. */
    @Override
    public boolean continuesLine() {
        return true;
    }

    @Override
    public boolean isInformationalOnly() {
        return true;
    }
}
