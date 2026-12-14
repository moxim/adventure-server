package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Take")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TakeActionData extends ActionData {
    private String thingId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.ITEM, thingId));
    }
}
