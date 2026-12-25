package com.pdg.adventure.view.command;

import com.vaadin.flow.component.Component;

import java.util.List;

/** A row of the condition or action list, with buttons that move it up and down. */
public interface MovableRow {

    /** Greys out the button of a direction the row cannot move in. */
    void setMovable(boolean canMoveUp, boolean canMoveDown);

    /** To be called whenever rows were added, moved or removed: the first cannot go up, the last cannot go down. */
    static void updateMoves(Component aRowsLayout) {
        List<MovableRow> rows = aRowsLayout.getChildren().filter(MovableRow.class::isInstance)
                                           .map(MovableRow.class::cast).toList();
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setMovable(i > 0, i < rows.size() - 1);
        }
    }
}
