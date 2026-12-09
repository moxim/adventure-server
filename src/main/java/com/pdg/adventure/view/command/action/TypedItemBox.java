package com.pdg.adventure.view.command.action;

/** The wording of the box that makes an action or condition work on the item the player typed. */
public final class TypedItemBox {

    public static final String LABEL = "The item the player typed (~)";
    public static final String TOOLTIP =
            "For a command like \"give ~\": the item named by the player's noun, found among the things carried "
            + "or lying here";

    private TypedItemBox() {
        // constants only
    }
}
