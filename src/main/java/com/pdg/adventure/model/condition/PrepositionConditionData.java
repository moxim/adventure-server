package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.Preposition")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PrepositionConditionData extends PreConditionData {

    private String prepositionText;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.PREPOSITION, prepositionText));
    }
}
