package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.Adjective2")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class Adjective2ConditionData extends PreConditionData {

    private String adjective2Text;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.ADJECTIVE, adjective2Text));
    }
}
