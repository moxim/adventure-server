package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Light")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LightActionData extends ActionData {
    private String thingId;
    private Integer lumen;
    /** Act on whichever item the player typed in the command (the "~" noun) instead of the one named here. */
    private boolean typedItem;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.ITEM, thingId));
    }
}
