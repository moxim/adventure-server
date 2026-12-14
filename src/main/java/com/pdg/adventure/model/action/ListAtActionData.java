package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** The container a ListAtAction lists: the item container of a location, or the player's pocket (by container id). */
@TypeAlias("action.ListAt")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ListAtActionData extends ActionData {
    private String containerId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.CONTAINER, containerId));
    }
}
