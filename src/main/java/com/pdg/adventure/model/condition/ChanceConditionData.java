package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.Chance")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ChanceConditionData extends PreConditionData {
    private Integer value;
}
