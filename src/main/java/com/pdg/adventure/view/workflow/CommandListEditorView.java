package com.pdg.adventure.view.workflow;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.router.*;

import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.command.CommandGrid;
import com.pdg.adventure.view.command.PreconditionActionFormatter;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.UserDialogs;
import com.pdg.adventure.view.support.ViewHints;

/**
 * Lists all commands of one type, shared by {@link WorkflowTwoEditorView} (Workflow II),
 * {@link WorkflowOneEditorView} (Workflow I), {@link ResponsesEditorView}
 * (Responses) and {@link SubWorkflowEditorView} (one sub-workflow) — the collections on {@code Workflow}
 * that authors browse the same way. The first three differ only in fixed pieces of data, handed to the
 * constructor. A sub-workflow additionally needs a second route parameter and keeps the author's order, so
 * the places where it differs are overridable. Editing one
 * command is a separate routed page ({@link SingleCommandEditorView} and its own
 * subclasses) reached by double-click or the grid's context menu, the same page-nav pattern
 * {@code com.pdg.adventure.view.command.CommandsMenuView}/{@code CommandEditorView} already use.
 * The grid itself (columns, ordering, double-click/context-menu wiring) is the shared
 * {@link CommandGrid}.
 */
public class CommandListEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final String itemLabel;
    private final String pageTitlePrefix;
    // SerializableFunction, not java.util.function.Function: this is only ever set once, in the
    // constructor - so it needs to actually survive session serialization rather than come back
    // null (unlike the grid's formatter, which populate() rebuilds from scratch on the next beforeEnter).
    private final SerializableFunction<WorkflowData, List<CommandData>> listAccessor;
    private final Class<? extends Component> editorViewClass;

    private final CommandGrid grid;
    private final VerticalLayout gridButtons;
    private final Button backButton;
    private final Button newCommandButton;

    private AdventureData adventureData;
    private WorkflowData workflowData;
    private String pageTitle;

    protected CommandListEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService,
                                     String anItemLabel, String aPageTitlePrefix, String aHelpText,
                                     String anEmptyStateText,
                                     SerializableFunction<WorkflowData, List<CommandData>> aListAccessor,
                                     Class<? extends Component> anEditorViewClass) {
        adventureService = anAdventureService;
        accessService = anAccessService;
        itemLabel = anItemLabel;
        pageTitlePrefix = aPageTitlePrefix;
        listAccessor = aListAccessor;
        editorViewClass = anEditorViewClass;

        Span helpText = new Span(aHelpText);
        helpText.getStyle().set("font-style", "italic").set("color", "var(--lumo-secondary-text-color)");

        grid = new CommandGrid(anEmptyStateText);
        grid.setEditAndDeleteHandlers(cmd -> navigateToEditor(cmd.getId()), cmd -> buildDeleteConfirmDialog(cmd).open());

        backButton = new Button("Back", _ -> navigateBack());
        backButton.addClickShortcut(Key.ESCAPE);

        newCommandButton = new Button("Create", _ -> navigateToEditor(null));

        gridButtons = new VerticalLayout(newCommandButton, backButton);
        gridButtons.setSpacing(true);
        gridButtons.setMaxWidth("10%");
        gridButtons.setMinWidth("10%");
        gridButtons.setWidth("10%");

        VerticalLayout gridSection = new VerticalLayout(ViewHints.doubleClickEditHint(), grid);

        HorizontalLayout hl = new HorizontalLayout(gridButtons, gridSection);
        hl.setSizeFull();
        hl.setFlexGrow(3, gridSection);

        setSizeFull();
        setMargin(true);
        setPadding(true);
        add(helpText, hl);
    }

    /** For a list that is not one of {@code WorkflowData}'s own: the subclass overrides {@link #commands()}. */
    protected CommandListEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService,
                                    String anItemLabel, String aHelpText, String anEmptyStateText,
                                    Class<? extends Component> anEditorViewClass) {
        this(anAdventureService, anAccessService, anItemLabel, "", aHelpText, anEmptyStateText, null,
             anEditorViewClass);
    }

    /** The list this screen shows and deletes from. */
    protected List<CommandData> commands() {
        return listAccessor.apply(workflowData);
    }

    /** The route parameters of the screen that edits the given entry, or a new one for {@code null}. */
    protected RouteParameters routeParameters(String aCommandIdOrNull) {
        RouteParam adventure = new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId());
        return aCommandIdOrNull == null
                ? new RouteParameters(adventure)
                : new RouteParameters(adventure, new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandIdOrNull));
    }

    /**
     * Reads further route parameters before the list is shown.
     *
     * @return {@code false} if the event was forwarded elsewhere and there is nothing to show
     */
    protected boolean readFurtherRouteParameters(BeforeEnterEvent anEvent, AdventureData anAdventureData) {
        return true;
    }

    protected String pageTitleFor(AdventureData anAdventureData) {
        return pageTitlePrefix + anAdventureData.getTitle();
    }

    /** Where "Back" leads. */
    protected void navigateBack() {
        HistoryNavigation.navigateUp(AdventureEditorView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
    }

    /** Puts the entries into the grid; also used after an entry has been deleted. */
    protected void showEntries(CommandGrid aGrid, List<CommandData> anEntries) {
        aGrid.showCommands(anEntries);
    }

    protected CommandGrid grid() {
        return grid;
    }

    /** Adds a button to the column left of the grid, above "Back". */
    protected void addListButton(Button aButton) {
        gridButtons.addComponentAtIndex(gridButtons.indexOf(backButton), aButton);
    }

    protected void saveAdventure() {
        adventureService.saveAdventureData(adventureData);
    }

    private void navigateToEditor(String aCommandId) {
        UI.getCurrent().navigate(editorViewClass, routeParameters(aCommandId));
    }

    protected void refreshGrid() {
        showEntries(grid, commands());
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty() || !readFurtherRouteParameters(event, resolvedAdventure.get())) {
            return;
        }
        pageTitle = pageTitleFor(resolvedAdventure.get());
        populate(resolvedAdventure.get());
    }

    private void populate(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        workflowData = adventureData.getWorkflowData();
        grid.setFormatter(new PreconditionActionFormatter(adventureData));
        refreshGrid();
    }

    /**
     * Package-private for testing: GridContextMenu item clicks have no reliable way to be
     * driven from a browserless test, so this builds the dialog (and wires its confirm
     * listener) in isolation from the context-menu click that triggers it.
     */
    ConfirmDialog buildDeleteConfirmDialog(CommandData aCommand) {
        ConfirmDialog dialog = UserDialogs.getConfirmDialog("Delete " + itemLabel, inSentence(itemLabel),
                                                              nameOf(aCommand));
        dialog.addConfirmListener(_ -> {
            commands().remove(aCommand);
            saveAdventure();
            refreshGrid();
        });
        return dialog;
    }

    /** The entry's words, or what it does when it has none. */
    private String nameOf(CommandData aCommand) {
        String words = DescriptionTexts.formatDescription(aCommand.getCommandDescription());
        return words.isEmpty()
               ? new PreconditionActionFormatter(adventureData).formatEntryWithoutWords(aCommand.getActions())
               : words;
    }

    // "Workflow I" is a name and stays as it is; "Response" is an ordinary word in a sentence
    private static String inSentence(String aLabel) {
        return aLabel.startsWith("Workflow") ? aLabel : aLabel.toLowerCase();
    }

}
