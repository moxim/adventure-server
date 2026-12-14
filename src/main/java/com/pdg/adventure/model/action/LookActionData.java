package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** LookAction: describes the current location; has no parameters of its own. */
@TypeAlias("action.Look")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LookActionData extends ActionData {
}
