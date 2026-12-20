package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** Runs the typed command again for every item that fits (PAW's DOALL). */
@TypeAlias("action.DoAll")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class DoAllActionData extends ActionData {
    private DoAllScope scope = DoAllScope.HERE;
    private String containerId; // only for INSIDE: the id of a location, the pocket or an item that holds things

    @Override
    public List<Reference> references() {
        return scope == DoAllScope.INSIDE ? Reference.of(new Reference(Reference.Kind.CONTAINER, containerId))
                                          : List.of();
    }
}
