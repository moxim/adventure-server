package com.pdg.adventure.model.condition;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("condition.Not")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class NotConditionData extends PreConditionData {
    private PreConditionData preCondition;

    @Override
    public List<Reference> references() {
        return preCondition == null ? List.of() : preCondition.references();
    }
}
