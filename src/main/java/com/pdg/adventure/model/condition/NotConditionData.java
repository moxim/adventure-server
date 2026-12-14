package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.Not")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class NotConditionData extends PreConditionData {
    private PreConditionData preCondition;

}
