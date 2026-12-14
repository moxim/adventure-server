package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("condition.ItemAt")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ItemAtConditionData extends PreConditionData {
    private String locationId;
    private String thingId;
}
