package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** Sets how long the game waits for the player before it moves on by itself. */
@TypeAlias("action.Time")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TimeActionData extends ActionData {
    /** The seconds the player may do nothing (1 to 999); 0 switches the timeout off. */
    private Integer seconds;
    /** Whether the countdown runs only while nothing has been typed. */
    private boolean onlyWhileNothingTyped;
}
