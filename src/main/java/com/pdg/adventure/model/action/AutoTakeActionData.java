package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** AutoTake: takes whichever item the player named; has no parameters of its own. */
@TypeAlias("action.AutoTake")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class AutoTakeActionData extends ActionData {
}
