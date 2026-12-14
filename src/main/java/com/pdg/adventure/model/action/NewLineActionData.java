package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** Ends the current line of text (PAW's NEWLINE). Has nothing to configure. */
@TypeAlias("action.NewLine")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class NewLineActionData extends ActionData {
}
