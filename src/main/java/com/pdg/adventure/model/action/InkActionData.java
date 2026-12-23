package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.GameColour;

/** Everything the game writes from now on is in this colour. */
@TypeAlias("action.Ink")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class InkActionData extends ActionData {
    /** {@code #RRGGBB} in upper case, or {@link GameColour#DEFAULT} for the application's own colour. */
    private String colour;
}
