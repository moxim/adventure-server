package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** The variable whose value a PrintAction shows. */
@TypeAlias("action.Print")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PrintActionData extends ActionData {
    private String variableName;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, variableName));
    }
}
