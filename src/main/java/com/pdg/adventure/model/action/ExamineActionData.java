package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** Examine: describes the item the player named; has no parameters of its own. */
@TypeAlias("action.Examine")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ExamineActionData extends ActionData {
}
