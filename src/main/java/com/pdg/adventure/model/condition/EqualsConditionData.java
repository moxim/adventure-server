package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.Equals")
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class EqualsConditionData extends PreConditionData {
    private String variableName;
    private Integer value;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.VARIABLE, variableName));
    }
}
