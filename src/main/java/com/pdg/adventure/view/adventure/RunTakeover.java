package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.function.SerializableRunnable;

import java.io.Serializable;

/**
 * Offers to end the game this browser session runs in another tab and start here instead. Another game may still
 * count as running when its tab was refreshed or crashed, which Vaadin notices only after missed heartbeats. On a
 * first entry the run view is not attached yet, so the offer waits for {@link #viewAttached()}.
 */
class RunTakeover implements Serializable {

    private final SerializableRunnable takeOver;
    private final SerializableRunnable back;
    private boolean pending;

    RunTakeover(SerializableRunnable aTakeOver, SerializableRunnable aBack) {
        takeOver = aTakeOver;
        back = aBack;
    }

    /** Opens the dialog now, or remembers it for {@link #viewAttached()}. */
    void offer(boolean isViewAttached) {
        if (isViewAttached) {
            open();
        } else {
            pending = true;
        }
    }

    /** Opens the dialog if one was offered before the view was attached; only once. */
    void viewAttached() {
        if (pending) {
            pending = false;
            open();
        }
    }

    private void open() {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Game already running");
        dialog.setText("You already have a game running in another tab.");
        dialog.setConfirmButton("End the other game and start here", _ -> takeOver.run());
        dialog.setCancelable(true);
        dialog.setCancelButton("Back", _ -> back.run());
        dialog.open();
    }
}
