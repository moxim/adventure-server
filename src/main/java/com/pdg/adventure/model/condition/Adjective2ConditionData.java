package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.Adjective2")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class Adjective2ConditionData extends PreConditionData {

    private String adjective2Text;
}
