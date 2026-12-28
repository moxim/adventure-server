package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;

/** Calls a sub-workflow; the actions after this one carry on afterwards (see {@code Workflow.call}). */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CallAction extends AbstractAction {

    @Getter
    private final String subWorkflowId;
    private final transient GameContext gameContext;

    public CallAction(String aSubWorkflowId, GameContext aGameContext) {
        subWorkflowId = aSubWorkflowId;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        return gameContext.callSubWorkflow(subWorkflowId);
    }
}
