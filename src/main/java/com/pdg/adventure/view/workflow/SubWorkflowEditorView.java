package com.pdg.adventure.view.workflow;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.command.CommandGrid;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Lists the entries of one sub-workflow. Unlike the other entry lists the order matters when the table runs, so the
 * entries are shown in the author's order, cannot be sorted, and can be moved up and down.
 */
@Route(value = "author/adventures/:adventureId/subworkflows/:subWorkflowId", layout = WorkflowMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class SubWorkflowEditorView extends CommandListEditorView {

    private final Button moveUpButton = new Button("Move up", _ -> moveSelected(-1));
    private final Button moveDownButton = new Button("Move down", _ -> moveSelected(1));

    private String adventureId;
    private SubWorkflowData subWorkflow;

    public SubWorkflowEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService, "Sub-workflow entry",
              "Entries run from top to bottom until an Exit. Called from a typed command, only entries whose words " +
              "match run; called from Workflow I or II, all do.",
              "No entries yet. Create one to get started.", SubWorkflowEntryEditorView.class);
        addListButton(moveUpButton);
        addListButton(moveDownButton);
        grid().getColumns().forEach(column -> column.setSortable(false));
        grid().addSelectionListener(_ -> updateMoveButtons());
        updateMoveButtons();
    }

    /**
     * The table named by the route. If the adventure has none with that id, the event is forwarded to the list of
     * sub-workflows and the result is empty. Shared with {@link SubWorkflowEntryEditorView}.
     */
    static Optional<SubWorkflowData> resolveOrForward(BeforeEnterEvent anEvent, AdventureData anAdventureData) {
        Optional<String> id = anEvent.getRouteParameters().get(RouteIds.SUB_WORKFLOW_ID.getValue())
                                     .map(AdventureRouteResolver::decodeRouteParam);
        Optional<SubWorkflowData> result = id.flatMap(anAdventureData.getWorkflowData()::findSubWorkflow);
        if (result.isEmpty()) {
            // TODO: Review needed — the text is not specified; unlike the other "not found" messages it says nothing about
            //  denied access, which is checked for the adventure
            FlashNotifier.flash("Sub-workflow not found: " + id.orElse(""));
            anEvent.forwardTo(SubWorkflowsMenuView.class, new RouteParameters(
                    new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureData.getId())));
        }
        return result;
    }

    /** The route parameters of a table's list, or of the entry with the given id. */
    static RouteParameters tableParameters(String anAdventureId, String aSubWorkflowId, String aCommandIdOrNull) {
        List<RouteParam> parameters = new ArrayList<>();
        parameters.add(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureId));
        parameters.add(new RouteParam(RouteIds.SUB_WORKFLOW_ID.getValue(), aSubWorkflowId));
        if (aCommandIdOrNull != null) {
            parameters.add(new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandIdOrNull));
        }
        return new RouteParameters(parameters.toArray(RouteParam[]::new));
    }

    @Override
    protected boolean readFurtherRouteParameters(BeforeEnterEvent anEvent, AdventureData anAdventureData) {
        Optional<SubWorkflowData> resolved = resolveOrForward(anEvent, anAdventureData);
        resolved.ifPresent(table -> {
            adventureId = anAdventureData.getId();
            subWorkflow = table;
        });
        return resolved.isPresent();
    }

    @Override
    protected String pageTitleFor(AdventureData anAdventureData) {
        return "Sub-workflow " + subWorkflow.getName() + " for " + anAdventureData.getTitle();
    }

    @Override
    protected List<CommandData> commands() {
        return subWorkflow.getCommands();
    }

    @Override
    protected RouteParameters routeParameters(String aCommandIdOrNull) {
        return tableParameters(adventureId, subWorkflow.getId(), aCommandIdOrNull);
    }

    @Override
    protected void navigateBack() {
        HistoryNavigation.navigateUp(SubWorkflowsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureId)));
    }

    @Override
    protected void showEntries(CommandGrid aGrid, List<CommandData> anEntries) {
        aGrid.showInGivenOrder(anEntries);
        aGrid.deselectAll();
        updateMoveButtons();
    }

    /**
     * Moves the entry by the given number of places and saves; nothing happens if that leads beyond an end of the
     * table. The moved entry stays selected, so that it can be moved again.
     */
    void move(CommandData anEntry, int aDelta) {
        List<CommandData> entries = commands();
        int from = entries.indexOf(anEntry);
        int to = from + aDelta;
        if (from < 0 || to < 0 || to >= entries.size()) {
            return;
        }
        entries.add(to, entries.remove(from));
        saveAdventure();
        refreshGrid();
        grid().select(anEntry);
    }

    private void moveSelected(int aDelta) {
        grid().getSelectedItems().stream().findFirst().ifPresent(entry -> move(entry, aDelta));
    }

    private void updateMoveButtons() {
        // -1 without a selection - and then the table may not be known yet, as in the constructor
        int index = grid().getSelectedItems().stream().findFirst()
                          .map(entry -> commands().indexOf(entry))
                          .orElse(-1);
        moveUpButton.setEnabled(index > 0);
        moveDownButton.setEnabled(index >= 0 && index < commands().size() - 1);
    }
}
