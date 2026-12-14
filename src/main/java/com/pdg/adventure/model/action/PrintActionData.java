package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** The variable whose value a PrintAction shows. */
@TypeAlias("action.Print")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PrintActionData extends ActionData {
    private String variableName;
}
