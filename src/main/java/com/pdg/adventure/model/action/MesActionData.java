package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** The message a MesAction shows (the authors see it as "Msg"); same reference as MessageActionData. */
@TypeAlias("action.Mes")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MesActionData extends ActionData {
    private String messageId;
}
