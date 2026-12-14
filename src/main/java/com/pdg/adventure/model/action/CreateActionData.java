package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Create")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CreateActionData extends ActionData {
    private String thingId;
    private String containerId; // i.e. location.id or thing.id

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.ITEM, thingId), new Reference(Reference.Kind.CONTAINER, containerId));
    }
}
