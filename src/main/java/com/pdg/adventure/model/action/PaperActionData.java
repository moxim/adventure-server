package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.GameColour;

/** The background of the play area, behind text and picture, has this colour from now on. */
@TypeAlias("action.Paper")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PaperActionData extends ActionData {
    /** {@code #RRGGBB} in upper case, or {@link GameColour#DEFAULT} for the application's own colour. */
    private String colour;
}
