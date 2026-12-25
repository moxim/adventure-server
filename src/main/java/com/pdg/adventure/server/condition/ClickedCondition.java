package com.pdg.adventure.server.condition;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * Gates a command on the player clicking inside an area of the picture grid (both corners included), read from
 * {@link GameContext#isClickWithin(Integer, Integer, Integer, Integer)} - the click is recorded there only while GameLoop runs the
 * Workflow II for it, for the same reason {@link PrepositionCondition} reads what the player typed from the context:
 * the command itself carries no input. A typed turn never has a click, so there this is never true. A missing
 * coordinate or a last cell before the first (half-filled or imported data) simply never matches.
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ClickedCondition extends AbstractCondition {

    @Getter
    private final Integer x0;
    @Getter
    private final Integer y0;
    @Getter
    private final Integer x1;
    @Getter
    private final Integer y1;
    private final transient GameContext gameContext;

    public ClickedCondition(Integer aX0, Integer aY0, Integer aX1, Integer aY1, GameContext aGameContext) {
        x0 = aX0;
        y0 = aY0;
        x1 = aX1;
        y1 = aY1;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (gameContext.isClickWithin(x0, y0, x1, y1)) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        // No failure message: a click elsewhere just means another Workflow II entry (or none) is meant.
        return result;
    }

    /** The command this condition belongs to ran: the click was understood (see GameLoop#processClick). */
    @Override
    public void commandApplied() {
        if (gameContext.isClickWithin(x0, y0, x1, y1)) {
            gameContext.markClickHandled();
        }
    }
}
