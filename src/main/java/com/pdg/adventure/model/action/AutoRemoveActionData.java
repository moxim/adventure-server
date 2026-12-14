package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** AutoRemove: removes whichever item the player named; has no parameters of its own. */
@TypeAlias("action.AutoRemove")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class AutoRemoveActionData extends ActionData {
}
