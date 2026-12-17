package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.PlayerAt")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PlayerAtConditionData extends PreConditionData {
    private String locationId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.LOCATION, locationId));
    }
}
