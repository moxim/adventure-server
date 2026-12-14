package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("action.SetVariable")
@Data
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SetVariableActionData extends ActionData {
    private String variableName;
    private Integer variableValue;
}
