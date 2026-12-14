package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("action.Drop")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class DropActionData extends ActionData {
    private String thingId;
}
