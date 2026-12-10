package com.pdg.adventure.view.workflow;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

/** Edits one entry of a sub-workflow; a new entry goes to the end of its table, an edited one keeps its place. */
@Route(value = "author/adventures/:adventureId/subworkflows/:subWorkflowId/:commandId/edit",
        layout = WorkflowMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/subworkflows/:subWorkflowId/new",
        layout = WorkflowMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class SubWorkflowEntryEditorView extends SingleCommandEditorView {

    private String adventureId;
    private transient SubWorkflowData subWorkflow;

    public SubWorkflowEntryEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService, "Sub-workflow entry", CommandListType.SUB_WORKFLOW,
              SubWorkflowEditorView.class);
    }

    @Override
    protected boolean readFurtherRouteParameters(BeforeEnterEvent anEvent, AdventureData anAdventureData) {
        Optional<SubWorkflowData> resolved = SubWorkflowEditorView.resolveOrForward(anEvent, anAdventureData);
        resolved.ifPresent(table -> {
            adventureId = anAdventureData.getId();
            subWorkflow = table;
        });
        return resolved.isPresent();
    }

    @Override
    protected List<CommandData> commands() {
        return subWorkflow.getCommands();
    }

    @Override
    protected RouteParameters routeParameters(String aCommandIdOrNull) {
        return SubWorkflowEditorView.tableParameters(adventureId, subWorkflow.getId(), aCommandIdOrNull);
    }
}
