package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** Speak: gives the quoted words to the named character as orders; has no parameters of its own. */
@TypeAlias("action.Speak")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SpeakActionData extends ActionData {
}
