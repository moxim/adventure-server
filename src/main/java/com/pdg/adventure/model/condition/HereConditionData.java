package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.Here")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class HereConditionData extends PreConditionData {

    private String thingId;
    /** Act on whichever item the player typed in the command (the "~" noun) instead of the one named here. */
    private boolean typedItem;
}
