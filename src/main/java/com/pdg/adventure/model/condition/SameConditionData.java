package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.Same")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SameConditionData extends PreConditionData {
    private String firstVariableName;
    private String secondVariableName;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, firstVariableName), new Reference(Reference.Kind.VARIABLE, secondVariableName));
    }
}
