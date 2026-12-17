package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.MoveItem")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MoveItemActionData extends ActionData {
    private String thingId;
    private String destinationId;
    /** Move whichever item the player typed in the command (the "~" noun) instead of the one in {@link #thingId}. */
    private boolean typedItem;

    public MoveItemActionData() {
    }

    public MoveItemActionData(final String anItemId, final String aContainerId) {
        thingId = anItemId;
        destinationId = aContainerId;
    }

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.ITEM, thingId), new Reference(Reference.Kind.CONTAINER, destinationId));
    }
}
