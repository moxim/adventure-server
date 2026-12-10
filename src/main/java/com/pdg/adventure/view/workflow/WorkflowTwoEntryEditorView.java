package com.pdg.adventure.view.workflow;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

@Route(value = "author/adventures/:adventureId/workflow2/:commandId/edit", layout = WorkflowMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/workflow2/new", layout = WorkflowMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class WorkflowTwoEntryEditorView extends SingleCommandEditorView {

    public WorkflowTwoEntryEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService, "Workflow II entry", CommandListType.WORKFLOW_TWO,
              WorkflowData::getCommands, WorkflowTwoEditorView.class);
    }
}
