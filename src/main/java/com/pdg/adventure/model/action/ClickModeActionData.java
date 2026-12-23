package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.ClickMode;

/** The click mode a ClickModeAction sets: ON or OFF. */
@TypeAlias("action.ClickMode")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ClickModeActionData extends ActionData {
    private ClickMode mode;
}
