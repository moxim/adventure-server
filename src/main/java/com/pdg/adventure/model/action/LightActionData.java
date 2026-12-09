package com.pdg.adventure.model.action;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LightActionData extends ActionData {
    private String thingId;
    private Integer lumen;
    /** Act on whichever item the player typed in the command (the "~" noun) instead of the one named here. */
    private boolean typedItem;
}
