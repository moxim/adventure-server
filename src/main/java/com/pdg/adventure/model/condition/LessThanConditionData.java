package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.LessThan")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LessThanConditionData extends PreConditionData {
    private String variableName;
    private Integer value;
}
