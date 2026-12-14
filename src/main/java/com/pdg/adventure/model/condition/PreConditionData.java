package com.pdg.adventure.model.condition;

import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.basic.BasicData;
import com.pdg.adventure.model.reference.Reference;

@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public abstract class PreConditionData extends BasicData {
    public String getPreconditionName() {
        return this.getClass().getSimpleName();
    }

    /** What this points at (items, locations, variables, ...); see {@link Reference}. Nothing by default. */
    public List<Reference> references() {
        return List.of();
    }
}
