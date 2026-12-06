package com.pdg.adventure.view.variable;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.VariableChoices;
import com.pdg.adventure.view.support.ViewSupporter;
import com.pdg.adventure.view.variable.VariableUsageTracker.VariableUsage;

/**
 * Lists the variables of an adventure: those the adventure stores and those only a command names (a variable typed
 * into a Set Variable action of a location or item command is not stored by the adventure). The engine's own
 * variables (VISITED, TURNS, ...) are not listed. A variable that a command still names cannot be deleted; the
 * unused ones can be removed one by one or all at once.
 */
@Route(value = "author/adventures/:adventureId/variables", layout = VariablesMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class VariablesMenuView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    /**
     * One variable in the list.
     *
     * @param startValue the value a game starts with; {@code null} when the adventure does not store the variable
     * @param usageCount how many places name the variable
     */
    record VariableRow(String name, Integer startValue, int usageCount) {
    }

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final Grid<VariableRow> grid = new Grid<>();
    private final Span variableCount = new Span();
    private transient AdventureData adventureData;
    private transient ListDataProvider<VariableRow> dataProvider;
    private String pageTitle;

    public VariablesMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        adventureService = anAdventureService;
        accessService = anAccessService;
        setSizeFull();

        Button backButton = new Button("Back", _ ->
                HistoryNavigation.navigateUp(AdventureEditorView.class,
                                             new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                                adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        Button removeUnusedButton = new Button("Remove unused", _ -> confirmRemoveUnused());
        removeUnusedButton.setTooltipText("Delete every variable that no command names");

        variableCount.getStyle().set("align-self", "center");
        VerticalLayout leftSide = new VerticalLayout(removeUnusedButton, backButton, variableCount);
        leftSide.setMaxWidth("30%");

        TextField searchField = new TextField();
        searchField.setWidth("50%");
        searchField.setPlaceholder("Search variables");
        searchField.setPrefixComponent(new Icon(VaadinIcon.SEARCH));
        searchField.setValueChangeMode(ValueChangeMode.EAGER);
        searchField.addValueChangeListener(e -> filter(e.getValue()));

        configureGrid();

        VerticalLayout rightSide = new VerticalLayout(searchField, grid);
        rightSide.setSizeFull();
        HorizontalLayout mainLayout = new HorizontalLayout(leftSide, rightSide);
        mainLayout.setSizeFull();

        setMargin(true);
        setPadding(true);
        add(mainLayout);
    }

    private void configureGrid() {
        grid.addColumn(VariableRow::name).setHeader("Name").setSortable(true).setFlexGrow(2);

        Span startHeader = new Span("Starting value");
        startHeader.getElement().setAttribute("title",
                "The value a game starts with. A variable that only commands name is created by the first Set Variable "
                + "action that runs, so it has no starting value here.");
        grid.addColumn(row -> row.startValue() == null ? "–" : String.valueOf(row.startValue()))
            .setHeader(startHeader).setAutoWidth(true);

        Span usedHeader = new Span("Used");
        usedHeader.getElement().setAttribute("title", "How many actions and conditions name this variable");
        grid.addColumn(VariableRow::usageCount).setHeader(usedHeader).setSortable(true).setAutoWidth(true);

        GridContextMenu<VariableRow> contextMenu = grid.addContextMenu();
        contextMenu.addItem("Find Usage", e -> e.getItem().ifPresent(this::showUsage));
        contextMenu.addItem("Delete", e -> e.getItem().ifPresent(this::confirmDelete));

        grid.addItemDoubleClickListener(e -> showUsage(e.getItem()));
        ViewSupporter.setSize(grid);
        grid.setEmptyStateText("No variables yet. A variable appears here once a Set Variable action names it.");
    }

    /**
     * All variables to list: the adventure's stored ones and the ones only commands name, without the engine's own,
     * in alphabetical order.
     */
    List<VariableRow> rows() {
        if (adventureData == null) {
            return List.of();
        }
        Map<String, List<VariableUsage>> usages = VariableUsageTracker.findAllUsages(adventureData);
        Set<String> builtIns = Set.copyOf(VariableChoices.of(null));
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER.thenComparing(String::compareTo));
        names.addAll(adventureData.variableNames());
        names.addAll(usages.keySet());
        names.removeAll(builtIns);

        return names.stream()
                    .map(name -> new VariableRow(name, adventureData.getVariableData().getVariableValue(name),
                                                 usages.getOrDefault(name, List.of()).size()))
                    .toList();
    }

    /** The stored variables that no command names. */
    List<String> unusedVariables() {
        return rows().stream()
                     .filter(row -> row.usageCount() == 0 && row.startValue() != null)
                     .map(VariableRow::name)
                     .toList();
    }

    private void showUsage(VariableRow row) {
        ViewSupporter.showUsages("Variable Usage", "variable", row.name(),
                                 VariableUsageTracker.findVariableUsages(adventureData, row.name()));
    }

    private void confirmDelete(VariableRow row) {
        if (row.usageCount() > 0) {
            Notification notification = Notification.show(
                    "Cannot delete variable '" + row.name() + "' because it is still named " + row.usageCount()
                    + " time(s). Please remove those references first.", 5000, Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        buildDeleteConfirmDialog(row).open();
    }

    // Package-private so a test can drive the dialog directly - a GridContextMenu item click has no reliable way to
    // be triggered from a browserless test.
    ConfirmDialog buildDeleteConfirmDialog(VariableRow row) {
        ConfirmDialog dialog = ViewSupporter.getConfirmDialog("Delete Variable", "variable", row.name());
        dialog.addConfirmListener(_ -> deleteVariables(List.of(row.name())));
        return dialog;
    }

    private void confirmRemoveUnused() {
        List<String> unused = unusedVariables();
        if (unused.isEmpty()) {
            Notification.show("Every variable is used by a command.", 3000, Notification.Position.MIDDLE);
            return;
        }
        buildRemoveUnusedDialog(unused).open();
    }

    ConfirmDialog buildRemoveUnusedDialog(List<String> unused) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Remove unused variables");
        dialog.setText("These " + unused.size() + " variable(s) are named by no command and will be deleted:\n\n"
                       + String.join(", ", unused));
        dialog.setCancelable(true);
        dialog.setConfirmText("Remove");
        dialog.addConfirmListener(_ -> deleteVariables(unused));
        return dialog;
    }

    /** Deletes the variables the adventure stores and saves; those no command names are gone from the list. */
    void deleteVariables(Collection<String> names) {
        names.forEach(name -> adventureData.getVariableData().getVariables().remove(name));
        adventureService.saveAdventureData(adventureData);
        refreshGrid();
    }

    private void filter(String searchTerm) {
        if (dataProvider == null) {
            return;
        }
        if (searchTerm == null || searchTerm.isBlank()) {
            dataProvider.clearFilters();
        } else {
            String lowerCase = searchTerm.trim().toLowerCase();
            dataProvider.setFilter(row -> row.name().toLowerCase().contains(lowerCase));
        }
    }

    private void refreshGrid() {
        List<VariableRow> rows = rows();
        dataProvider = new ListDataProvider<>(rows);
        grid.setDataProvider(dataProvider);
        variableCount.setText("Total variables: " + rows.size());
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
        pageTitle = "Variables for " + adventureData.getTitle();
        refreshGrid();
    }
}
