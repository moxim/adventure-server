package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * PAW's PAPER: the background of the play area, behind the text and the picture, has this colour from now on; null goes
 * back to the default. Tells nothing.
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PaperAction extends AbstractAction {

    private final GameColour paper;
    private final transient GameContext gameContext;

    public PaperAction(GameColour aPaper, GameContext aGameContext) {
        paper = aPaper;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        gameContext.setPaper(paper);
        return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
    }

    @Override
    public boolean isInformationalOnly() {
        return true;
    }
}
