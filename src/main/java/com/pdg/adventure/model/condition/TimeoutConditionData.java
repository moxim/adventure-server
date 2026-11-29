package com.pdg.adventure.model.condition;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** The Processes are running because the player did nothing in time. Takes no settings. */
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TimeoutConditionData extends PreConditionData {
}
