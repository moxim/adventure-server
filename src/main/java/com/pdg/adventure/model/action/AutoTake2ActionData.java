package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** AutoTake2: takes whichever item the player named out of one place (PAW's AUTOT). */
@TypeAlias("action.AutoTake2")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class AutoTake2ActionData extends ActionData {
    private String containerId; // the id of a location, the pocket or an item that holds things

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.CONTAINER, containerId));
    }
}
