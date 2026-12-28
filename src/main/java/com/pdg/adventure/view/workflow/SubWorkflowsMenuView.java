package com.pdg.adventure.view.workflow;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.GridMenus;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.UserDialogs;
import com.pdg.adventure.view.support.ViewHints;
import com.pdg.adventure.view.workflow.SubWorkflowUsageTracker.SubWorkflowUsage;

/**
 * Lists the sub-workflows of an adventure: the named tables an author calls from other tables. A name is required and
 * unique within the adventure, ignoring case. A table that is called from elsewhere cannot be deleted.
 */
@Route(value = "author/adventures/:adventureId/subworkflows", layout = WorkflowMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class SubWorkflowsMenuView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    private static final String SUB_WORKFLOW = "sub-workflow";

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final Grid<SubWorkflowData> grid = new Grid<>();
    private transient AdventureData adventureData;
    private String pageTitle;

    public SubWorkflowsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        adventureService = anAdventureService;
        accessService = anAccessService;
        setSizeFull();

        Button createButton = new Button("Create", _ -> buildCreateDialog().open());

        Button backButton = new Button("Back", _ ->
                HistoryNavigation.navigateUp(AdventureEditorView.class,
                                             new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                                adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(createButton, backButton);
        leftSide.setMaxWidth("30%");

        configureGrid();

        VerticalLayout rightSide = new VerticalLayout(ViewHints.doubleClickHint("open the table"), grid);
        rightSide.setSizeFull();
        HorizontalLayout mainLayout = new HorizontalLayout(leftSide, rightSide);
        mainLayout.setSizeFull();

        setMargin(true);
        setPadding(true);
        add(mainLayout);
    }

    private void configureGrid() {
        grid.addColumn(SubWorkflowData::getName).setHeader("Name").setFlexGrow(1);
        grid.addColumn(subWorkflow -> subWorkflow.getCommands().size()).setHeader("Entries").setAutoWidth(true)
            .setFlexGrow(0);
        // TODO: Review needed — the format of "Used by" is not specified: callers joined with "; ", a dash for none
        grid.addColumn(this::usedBy).setHeader("Used by").setTooltipGenerator(this::usedBy).setFlexGrow(3);

        GridContextMenu<SubWorkflowData> contextMenu = grid.addContextMenu();
        GridMenus.openOnRowsOnly(contextMenu);
        contextMenu.addItem("Open", e -> e.getItem().ifPresent(this::open));
        contextMenu.addItem("Rename", e -> e.getItem().ifPresent(item -> buildRenameDialog(item).open()));
        contextMenu.addItem("Find Usage", e -> e.getItem().ifPresent(this::showUsage));
        contextMenu.addItem("Delete", e -> e.getItem().ifPresent(this::confirmDelete));

        grid.addItemDoubleClickListener(e -> open(e.getItem()));

        ViewHints.setSize(grid);
        grid.setEmptyStateText("No sub-workflows yet. Create one to get started.");
    }

    /** Shows the entries of the table. */
    private void open(SubWorkflowData aSubWorkflow) {
        UI.getCurrent().navigate(SubWorkflowEditorView.class,
                                 SubWorkflowEditorView.tableParameters(adventureData.getId(), aSubWorkflow.getId(),
                                                                       null));
    }

    /** Who calls the table, each caller once however many CALLs it holds. */
    private List<SubWorkflowUsage> callers(SubWorkflowData aSubWorkflow) {
        return SubWorkflowUsageTracker.findCallers(adventureData, aSubWorkflow.getId()).stream().distinct().toList();
    }

    private String usedBy(SubWorkflowData aSubWorkflow) {
        List<SubWorkflowUsage> callers = callers(aSubWorkflow);
        return callers.isEmpty()
               ? "–"
               : callers.stream().map(SubWorkflowUsage::getDisplayText).collect(Collectors.joining("; "));
    }

    private List<SubWorkflowData> subWorkflows() {
        return adventureData.getWorkflowData().getSubWorkflows();
    }

    /**
     * Adds an empty table and saves.
     *
     * @return whether the name was accepted
     */
    boolean create(String aName) {
        if (nameProblem(aName, null).isPresent()) {
            return false;
        }
        SubWorkflowData subWorkflow = new SubWorkflowData();
        subWorkflow.setName(aName.trim());
        subWorkflows().add(subWorkflow);
        saveAndRefresh();
        return true;
    }

    /**
     * Renames the table, which keeps its id and so its callers, and saves.
     *
     * @return whether the name was accepted
     */
    boolean rename(SubWorkflowData aSubWorkflow, String aName) {
        if (nameProblem(aName, aSubWorkflow).isPresent()) {
            return false;
        }
        aSubWorkflow.setName(aName.trim());
        saveAndRefresh();
        return true;
    }

    /** What is wrong with the name for the given table ({@code null} for a new one), empty when it can be used. */
    private Optional<String> nameProblem(String aName, SubWorkflowData aSubWorkflow) {
        if (aName == null || aName.isBlank()) {
            return Optional.of("A name is required.");
        }
        String name = aName.trim();
        Predicate<SubWorkflowData> isAnother =
                other -> aSubWorkflow == null || !other.getId().equals(aSubWorkflow.getId());
        boolean taken = subWorkflows().stream().filter(isAnother)
                                      .anyMatch(other -> name.equalsIgnoreCase(other.getName()));
        return taken ? Optional.of("A sub-workflow with this name already exists.") : Optional.empty();
    }

    private Dialog buildCreateDialog() {
        return buildNameDialog("New Sub-workflow", "Create", null);
    }

    // Package-private so a test can drive the dialog directly - a GridContextMenu item click has no reliable way to
    // be triggered from a browserless test.
    Dialog buildRenameDialog(SubWorkflowData aSubWorkflow) {
        return buildNameDialog("Rename Sub-workflow", "Rename", aSubWorkflow);
    }

    private Dialog buildNameDialog(String aHeader, String aConfirmText, SubWorkflowData aSubWorkflow) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(aHeader);

        TextField nameField = new TextField("Name");
        nameField.setWidth("300px");
        nameField.setAutofocus(true);
        if (aSubWorkflow != null && aSubWorkflow.getName() != null) {
            nameField.setValue(aSubWorkflow.getName());
        }

        Button confirmButton = new Button(aConfirmText, _ -> {
            String name = nameField.getValue();
            Optional<String> problem = nameProblem(name, aSubWorkflow);
            if (problem.isPresent()) {
                nameField.setErrorMessage(problem.get());
                nameField.setInvalid(true);
                return;
            }
            if (aSubWorkflow == null) {
                create(name);
            } else {
                rename(aSubWorkflow, name);
            }
            dialog.close();
        });
        confirmButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialog.add(nameField);
        dialog.getFooter().add(new Button("Cancel", _ -> dialog.close()), confirmButton);
        return dialog;
    }

    private void showUsage(SubWorkflowData aSubWorkflow) {
        UserDialogs.showUsages("Sub-workflow Usage", SUB_WORKFLOW, aSubWorkflow.getName(), callers(aSubWorkflow));
    }

    /** Asks before deleting a table; a table that is called from elsewhere is refused, listing the callers. */
    void confirmDelete(SubWorkflowData aSubWorkflow) {
        List<SubWorkflowUsage> callers = callers(aSubWorkflow);
        if (!callers.isEmpty()) {
            UserDialogs.showUsages("Cannot delete sub-workflow", SUB_WORKFLOW, aSubWorkflow.getName(), callers);
            return;
        }
        buildDeleteConfirmDialog(aSubWorkflow).open();
    }

    ConfirmDialog buildDeleteConfirmDialog(SubWorkflowData aSubWorkflow) {
        ConfirmDialog dialog = UserDialogs.getConfirmDialog("Delete Sub-workflow", SUB_WORKFLOW,
                                                              aSubWorkflow.getName());
        dialog.addConfirmListener(_ -> {
            subWorkflows().removeIf(other -> other.getId().equals(aSubWorkflow.getId()));
            saveAndRefresh();
        });
        return dialog;
    }

    private void saveAndRefresh() {
        adventureService.saveAdventureData(adventureData);
        refreshGrid();
    }

    private void refreshGrid() {
        // TODO: Review needed — the order of the list is not specified: by name, ignoring case
        grid.setItems(subWorkflows().stream()
                                    .sorted(Comparator.comparing(SubWorkflowData::getName,
                                                                 Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER)))
                                    .toList());
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolved = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolved.isEmpty()) {
            return;
        }
        adventureData = resolved.get();
        pageTitle = "Sub-workflows for " + adventureData.getTitle();
        refreshGrid();
    }
}
