package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("action.MovePlayer")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MovePlayerActionData extends ActionData {
    private String locationId;
}
