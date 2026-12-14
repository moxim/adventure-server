package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** CALL: runs a sub-workflow, referenced by its id. */
@TypeAlias("action.Call")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CallActionData extends ActionData {
    private String subWorkflowId;
}
