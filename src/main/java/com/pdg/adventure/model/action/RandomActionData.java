package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;
import com.pdg.adventure.model.reference.DefinesVariable;

/** The variable a RandomAction sets to a random number. */
@TypeAlias("action.Random")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class RandomActionData extends ActionData implements DefinesVariable {
    private String variableName;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, variableName));
    }

    @Override
    public int startValue() {
        return 0;
    }
}
