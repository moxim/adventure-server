package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** CALL: runs a sub-workflow, referenced by its id. */
@TypeAlias("action.Call")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CallActionData extends ActionData {
    private String subWorkflowId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.SUB_WORKFLOW, subWorkflowId));
    }
}
