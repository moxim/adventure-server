package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** Workflow II is running because the player did nothing in time. Takes no settings. */
@TypeAlias("condition.Timeout")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class TimeoutConditionData extends PreConditionData {
}
