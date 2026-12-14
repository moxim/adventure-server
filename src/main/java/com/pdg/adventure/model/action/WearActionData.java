package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("action.Wear")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class WearActionData extends ActionData {
    private String thingId;
}
