package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.IncrementVariable")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class IncrementVariableActionData extends ActionData {
    private String variableName;
    private Integer value;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, variableName));
    }
}
