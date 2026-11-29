package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;

/**
 * Lays a picture over an area of the 20 x 20 grid of the picture on show, e.g. an open door over the closed one the
 * player just clicked. Does nothing, and still succeeds, when no picture is on show, a number or the picture is missing
 * (half-filled or imported data), or the area has no size or reaches off the grid; tells nothing. See
 * {@link GameContext#showOverlay(Integer, Integer, Integer, Integer, String)} for how long the overlay stays.
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class OverlayAction extends AbstractAction {

    private final Integer x;
    private final Integer y;
    private final Integer width;
    private final Integer height;
    private final String pictureId;
    private final transient GameContext gameContext;

    public OverlayAction(Integer aX, Integer aY, Integer aWidth, Integer aHeight, String aPictureId,
                         GameContext aGameContext) {
        x = aX;
        y = aY;
        width = aWidth;
        height = aHeight;
        pictureId = aPictureId;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        gameContext.showOverlay(x, y, width, height, pictureId);
        return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
    }

    @Override
    public boolean isInformationalOnly() {
        return true;
    }
}
