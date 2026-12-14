package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.Same")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SameConditionData extends PreConditionData {
    private String firstVariableName;
    private String secondVariableName;
}
