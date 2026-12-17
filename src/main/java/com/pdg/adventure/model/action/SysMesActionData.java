package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** The system message a SysMesAction shows (the authors see it as "SystemMsg"), by its key id, e.g. "15". */
@TypeAlias("action.SysMes")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SysMesActionData extends ActionData {
    private String messageKeyId;
}
