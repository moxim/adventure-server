package com.pdg.adventure.model;

/** Whether the game accepts clicks on the picture, set by the ClickMode action. A game starts with {@link #OFF}. */
public enum ClickMode {
    /** A click on the picture is a turn: it runs Workflow II, where a Clicked condition can answer it. */
    ON,
    /** Clicks on the picture are ignored: no text, no turn, and a running countdown carries on. */
    OFF
}
