package com.pdg.adventure.model.condition;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CarriedConditionData extends PreConditionData {
    private String itemId;
    /** Act on whichever item the player typed in the command (the "~" noun) instead of the one named here. */
    private boolean typedItem;
}
