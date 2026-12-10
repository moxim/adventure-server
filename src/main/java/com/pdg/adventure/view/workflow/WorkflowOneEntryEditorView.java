package com.pdg.adventure.view.workflow;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

@Route(value = "author/adventures/:adventureId/workflow1/:commandId/edit", layout = WorkflowMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/workflow1/new", layout = WorkflowMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class WorkflowOneEntryEditorView extends SingleCommandEditorView {

    public WorkflowOneEntryEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService, "Workflow I entry", CommandListType.WORKFLOW_ONE,
              WorkflowData::getWorkflowOne, WorkflowOneEditorView.class);
    }
}
