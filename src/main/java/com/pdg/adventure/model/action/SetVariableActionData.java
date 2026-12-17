package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;
import com.pdg.adventure.model.reference.DefinesVariable;

@TypeAlias("action.SetVariable")
@Data
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SetVariableActionData extends ActionData implements DefinesVariable {
    private String variableName;
    private Integer value;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, variableName));
    }

    @Override
    public int startValue() {
        return value == null ? 0 : value;
    }
}
