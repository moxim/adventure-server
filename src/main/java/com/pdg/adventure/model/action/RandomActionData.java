package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** The variable a RandomAction sets to a random number. */
@TypeAlias("action.Random")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class RandomActionData extends ActionData {
    private String variableName;
}
