package com.pdg.adventure.view.command;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.grid.contextmenu.GridMenuItem;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.pdg.adventure.model.Word.Type.*;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.VocabularyPicker;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;

/**
 * The editor of one command chain of a location or of an item, or of one of an item's orders. The routes are on the
 * subclasses, see {@link AbstractCommandsMenuView}.
 */
public abstract class AbstractCommandEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EditorLifecycle<CommandViewModel> lifecycle =
            new EditorLifecycle<>(CommandViewModel.class, "the command");
    private final VocabularyPicker nounSelector;
    private final VocabularyPicker adjectiveSelector;
    private final VocabularyPicker verbSelector;
    private final Span preconditionAndActionHolder;
    private PreconditionActionEditor preconditionActionEditor;
    private transient String commandId;
    private String pageTitle;
    private LocationData locationData;
    private AdventureData adventureData;
    // The adventure's variables as stored when this view was entered. The action editors add every name the author
    // picks to adventureData at once (so conditions can offer it); only the names the saved command keeps are stored.
    private Map<String, Integer> storedVariables = new HashMap<>();
    private ItemData itemData;
    private CommandProviderData commandProviderData;
    private transient CommandViewModel cvm;
    private transient CommandData commandData;
    private final Grid<CommandData> commandChainGrid; // Grid to display all commands in the chain
    private transient PreconditionActionFormatter chainFormatter; // Renders chain rows as friendly text
    private transient CommandChainData currentCommandChain; // The command chain being edited
    private int selectedCommandIndex = 0; // Which command in the chain we're currently editing
    // The precondition/action editor works on copies (EditingCopy). The command whose rows it shows, and the edited
    // rows of the chain's commands it showed before: switching, moving or deleting must not lose them before Save.
    // Reset and a new load drop them.
    private transient CommandData shownCommand;
    private final transient Map<CommandData, CommandData> keptRows = new IdentityHashMap<>();
    // Moving and deleting change the stored chain at once; Reset goes back to this
    private transient ChainState resetState;
    // Not used here: handed back to the commands list, see CommandsMenuView
    private transient QueryParameters queryParameters = QueryParameters.empty();

    /** The chain and its trigger when the view was entered or last written; the chain is null for a new command. */
    private record ChainState(String chainId, CommandChainData chain, List<CommandData> commands,
                              CommandViewModel trigger) {
    }

    protected AbstractCommandEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        adventureService = anAdventureService;
        accessService = anAccessService;

        verbSelector = new VocabularyPickerField("Verb", "You may filter on verbs.");
        verbSelector.setHelperText("Select at least a verb.");
        adjectiveSelector = new VocabularyPickerField("Adjective", "You may filter on adjectives.");
        nounSelector = new VocabularyPickerField("Noun", "You may filter on nouns.");

        setUpBinding();

        HorizontalLayout commandLayout = new HorizontalLayout(verbSelector, adjectiveSelector, nounSelector);

        setUpLifecycle();

        // Create command chain grid
        commandChainGrid = createCommandChainGrid();

        // Add context menu for reordering and deleting commands from the chain
        GridContextMenu<CommandData> contextMenu = commandChainGrid.addContextMenu();
        GridMenuItem<CommandData> moveUpItem = contextMenu.addItem("Move Up", event -> {
            event.getItem().ifPresent(item -> moveCommandInChain(item, -1));
        });
        GridMenuItem<CommandData> moveDownItem = contextMenu.addItem("Move Down", event -> {
            event.getItem().ifPresent(item -> moveCommandInChain(item, 1));
        });
        contextMenu.addItem("Delete", event -> {
            event.getItem().ifPresent(this::deleteCommandFromChain);
        });
        // Grey out Move Up / Move Down at the chain's respective ends
        contextMenu.setDynamicContentProvider(context -> {
            CommandData item = context.item();
            if (item == null || currentCommandChain == null) {
                return false;
            }
            int index = currentCommandChain.getCommands().indexOf(item);
            moveUpItem.setEnabled(index > 0);
            moveDownItem.setEnabled(index < currentCommandChain.getCommands().size() - 1);
            return true;
        });

        VerticalLayout vl1 = new VerticalLayout();
        vl1.add(new Span("Command Chain"));
        vl1.add(commandChainGrid, lifecycle.buttons());

        preconditionAndActionHolder = new Span();
        VerticalLayout details = new VerticalLayout(new NativeLabel("Preconditions & Actions"), preconditionAndActionHolder);
        HorizontalLayout hl1 = new HorizontalLayout(vl1, details);

        add(commandLayout, hl1);
    }

    private Grid<CommandData> createCommandChainGrid() {
        final Grid<CommandData> newCommandChainGrid = new Grid<>(CommandData.class, false);

        newCommandChainGrid.addColumn(new ComponentRenderer<>(cmd -> CommandGrid.stack(preconditionLabels(cmd))))
                           .setHeader("Preconditions").setAutoWidth(true);
        newCommandChainGrid.addColumn(new ComponentRenderer<>(cmd -> CommandGrid.stack(actionLabels(cmd))))
                           .setHeader("Actions").setAutoWidth(true);
        newCommandChainGrid.addThemeVariants(GridVariant.LUMO_WRAP_CELL_CONTENT);

        newCommandChainGrid.setSelectionMode(Grid.SelectionMode.SINGLE);
        newCommandChainGrid.setMaxHeight("300px"); // Limit height so it doesn't dominate the UI
        newCommandChainGrid.setMinWidth("630px");
        newCommandChainGrid.addSelectionListener(selection -> {
            selection.getFirstSelectedItem().ifPresent(selectedCommand -> {
                // Find the index of the selected command
                if (currentCommandChain != null) {
                    selectedCommandIndex = currentCommandChain.getCommands().indexOf(selectedCommand);
                    if (selectedCommandIndex >= 0) {
                        commandData = selectedCommand;
                        // Show the precondition/action editor for this command
                        showRowsOf(commandData);
                    }
                }
            });
        });
        return newCommandChainGrid;
    }

    /** Lines for the command-chain grid's "Actions" column, one per action: friendly text, never a class name. */
    List<String> actionLabels(CommandData cmd) {
        return chainFormatter.formatActions(cmd.getActions());
    }

    /** Lines for the command-chain grid's "Preconditions" column, one per precondition: friendly text, never a class name. */
    List<String> preconditionLabels(CommandData cmd) {
        return chainFormatter.formatConditions(cmd.getPreConditions());
    }

    private void setUpBinding() {
        final Binder<CommandViewModel> binder = lifecycle.binder();
        binder.forField(verbSelector).asRequired("Verb is required")
              .withValidator(word -> word != null && !word.getText().isEmpty(), "Please select a verb with text")
              .bind(CommandViewModel::getVerb, CommandViewModel::setVerb);
        binder.forField(adjectiveSelector).bind(CommandViewModel::getAdjective, CommandViewModel::setAdjective);
        binder.forField(nounSelector).bind(CommandViewModel::getNoun, CommandViewModel::setNoun);
    }

    /**
     * The action editors are checked only when Save is pressed: checking marks their empty required fields in red,
     * which would happen the moment an action is added.
     */
    private void setUpLifecycle() {
        lifecycle.onBack(this::backTarget);
        lifecycle.checkBeforeSave(proceed -> {
            if (preconditionActionEditor.validate()) {
                proceed.run();
            }
        });
        lifecycle.onSave(this::store);
        lifecycle.onSaved(lifecycle::back);
        lifecycle.onReset(this::restoreChain);
    }

    private void rememberChain() {
        CommandChainData chain = commandId == null ? null : commandProviderData.getAvailableCommands().get(commandId);
        resetState = new ChainState(commandId, chain, chain == null ? List.of() : List.copyOf(chain.getCommands()), cvm);
    }

    /** Undoes moved and deleted commands and edited rows. The selected command stays selected if it is still there. */
    private void restoreChain() {
        forgetKeptRows();
        commandId = resetState.chainId();
        cvm = resetState.trigger();
        lifecycle.replaceBean(cvm);
        fixTriggerToItem();
        CommandChainData chain = resetState.chain();
        if (chain != null) {
            chain.setCommands(new ArrayList<>(resetState.commands()));
            // deleting the last command has removed the chain from the table
            commandProviderData.getAvailableCommands().put(commandId, chain);
            selectedCommandIndex = chain.getCommands().indexOf(commandData);
        }
        populateCommandChain();
    }

    private EditorLifecycle.BackTarget backTarget() {
        if (adventureData == null) {
            return null;
        }
        RouteParameters parameters = itemData != null
                ? RouteIds.item(adventureData.getId(), itemData.getId())
                : new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                      new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()));
        return new EditorLifecycle.BackTarget(listView(), parameters, queryParameters);
    }

    /** Saves as the Save button does; package-private for tests. */
    boolean save() {
        return lifecycle.save();
    }

    // Repeatable: the command is remembered before the adventure is stored, so a second try does not add it again.
    private void store(CommandViewModel aModel) {
        CommandData command = commandData != null ? commandData : new CommandData();
        command.setCommandDescription(aModel.getData());
        preconditionActionEditor.saveToCommand(command);
        List<CommandData> written = new ArrayList<>(List.of(command));
        keptRows.forEach((kept, rows) -> {
            if (kept != shownCommand) {
                kept.setPreConditions(rows.getPreConditions());
                kept.setActions(rows.getActions());
                written.add(kept);
            }
        });
        commandData = command;
        commandId = CommandChains.put(commandProviderData, commandId, command);
        currentCommandChain = commandProviderData.getAvailableCommands().get(commandId);
        if (adventureData.getVariableData() != null) {
            for (CommandData each : written) {
                storedVariables = new HashMap<>(
                        CommandVariables.keepStoredAndDefined(adventureData.getVariableData(), storedVariables, each));
            }
        }
        // Reset goes back to what is written here even if storing fails: the trigger and the rows cannot go further back
        rememberChain();
        // everything the command refers to is part of the adventure: its words and variables too
        adventureService.saveAdventureData(adventureData);
    }

    /** The table of the item that this editor edits. */
    protected CommandProviderData tableOf(ItemData anItem) {
        return anItem.getCommandProviderData();
    }

    protected Class<? extends AbstractCommandsMenuView> listView() {
        return CommandsMenuView.class;
    }

    /** What one entry of the table is called in the page title. */
    protected String entryName() {
        return "Command";
    }

    /** An item's command is about the item itself, so its noun and adjective are the item's and cannot be changed. */
    protected boolean fixesTriggerToItem() {
        return true;
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    /** Package-private for testing. */
    VocabularyPicker getVerbSelector() {
        return verbSelector;
    }

    /** Package-private for testing. */
    VocabularyPicker getNounSelector() {
        return nounSelector;
    }

    /** Package-private for testing. */
    VocabularyPicker getAdjectiveSelector() {
        return adjectiveSelector;
    }

    /**
     * Test/loader seam: set the id (command specification) of the command chain to edit.
     * Mirrors {@code DirectionEditorView.setUpLoading(String)}; normally {@link #beforeEnter}
     * derives this from the route parameters.
     */
    protected void setUpLoading(String aCommandId) {
        commandId = aCommandId;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        AdventureData adventure = resolvedAdventure.get();
        queryParameters = event.getLocation().getQueryParameters();
        final Optional<String> optionalCommandId = event.getRouteParameters().get(RouteIds.COMMAND_ID.getValue());
        // Cold-load (bookmark/refresh) navigation can deliver this route parameter percent-
        // encoded; in-app navigate() preserves the raw value. AdventureRouteResolver
        // .decodeRouteParam performs percent-only decoding with graceful fallback for both.
        // commandId is a chain's own stable id (opaque), not anything derived from its
        // trigger - pageTitle is set from the actual resolved chain, in setData() below.
        commandId = optionalCommandId.map(AdventureRouteResolver::decodeRouteParam).orElse(null);
        if (event.getRouteParameters().get(RouteIds.ITEM_ID.getValue()).isPresent()) {
            AdventureRouteResolver.resolveItemOrForward(adventure, event)
                                  .ifPresent(item -> setData(adventure, null, item));
        } else {
            AdventureRouteResolver.resolveLocationOrForward(adventure, event)
                                  .ifPresent(location -> setData(adventure, location, null));
        }
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        lifecycle.beforeLeave(event);
    }

    /** Edits a command of the location or of the item; the other one is null. */
    private void setData(AdventureData anAdventureData, LocationData aLocationData, ItemData anItemData) {
        adventureData = anAdventureData;
        locationData = aLocationData;
        itemData = anItemData;
        chainFormatter = new PreconditionActionFormatter(adventureData);
        storedVariables = adventureData.getVariableData() == null
                ? new HashMap<>() : new HashMap<>(adventureData.getVariableData().getVariables());

        commandProviderData = itemData != null
                ? tableOf(itemData)
                : locationData.getCommandProviderData();

        createPreconditionActionEditor();
        CommandDescriptionData commandDescriptionData = findCommandDescription();
        populateSelectors();

        cvm = new CommandViewModel(commandDescriptionData);
        lifecycle.load(cvm);
        forgetKeptRows();
        rememberChain();

        fixTriggerToItem();

        // Populate the command chain grid and load the selected command into the editor
        populateCommandChain();
    }

    /**
     * Builds the precondition/action editor, once adventureData is available: its action/condition leaf editors
     * dereference adventureData when a command is loaded.
     */
    private void createPreconditionActionEditor() {
        if (preconditionActionEditor == null) {
            preconditionActionEditor = new PreconditionActionEditor(adventureData);
            preconditionActionEditor.setOnChange(lifecycle::markChanged);
            preconditionAndActionHolder.add(preconditionActionEditor);
        }
    }

    /**
     * The trigger of the command to edit, or an empty one for a new command; sets the page title to match. commandId
     * is a chain's own stable id, not anything derived from its trigger.
     */
    private CommandDescriptionData findCommandDescription() {
        CommandChainData commandChain = commandId == null || commandId.isEmpty()
                ? null : commandProviderData.getAvailableCommands().get(commandId);
        if (commandChain == null || commandChain.getCommands().isEmpty()) {
            pageTitle = "New " + entryName();
            return newTrigger();
        }
        CommandDescriptionData description = commandChain.getCommands().getFirst().getCommandDescription();
        pageTitle = "Edit " + entryName() + ": " + DescriptionTexts.getDescriptionText(description);
        return description;
    }

    private void populateSelectors() {
        VocabularyData vocabularyData = adventureData.getVocabularyData();
        if (!fixesTriggerToItem()) {
            // an order is usually meant for any thing ("get ~"), so the wildcard noun has to be there to pick
            vocabularyData.ensureWildcardNoun();
        }
        nounSelector.populate(vocabularyData.getRootWords(NOUN));
        adjectiveSelector.populate(vocabularyData.getRootWords(ADJECTIVE));
        verbSelector.populate(vocabularyData.getRootWords(VERB));
    }

    private boolean isAboutTheItem() {
        return itemData != null && fixesTriggerToItem();
    }

    /** The trigger of a new command: empty, but for the words of the item it is about. */
    private CommandDescriptionData newTrigger() {
        if (!isAboutTheItem()) {
            return new CommandDescriptionData();
        }
        DescriptionData item = itemData.getDescriptionData();
        return new CommandDescriptionData(null, item.getAdjective(), item.getNoun());
    }

    /**
     * A command of the item itself always has the item's own noun and adjective. To be called whenever the form was
     * filled, as a stored command may still have the words the item had before.
     */
    private void fixTriggerToItem() {
        if (!isAboutTheItem()) {
            return;
        }
        DescriptionData itemDescription = itemData.getDescriptionData();
        Word itemNoun = itemDescription.getNoun();
        if (itemNoun != null) {
            fixWord(nounSelector, itemNoun);
        }
        Word itemAdjective = itemDescription.getAdjective();
        if (itemAdjective != null) {
            fixWord(adjectiveSelector, itemAdjective);
        } else {
            adjectiveSelector.setHelperText("Why not give this a descriptive adjective?");
        }
        nounSelector.setReadOnly(true);
        adjectiveSelector.setReadOnly(true);
    }

    private static void fixWord(VocabularyPicker aSelector, Word aWord) {
        aSelector.setValue(aWord);
        aSelector.setHelperText("This is always set to \"" + aWord.getText()
                                + "\" because this command is for the item itself.");
    }

    /**
     * Populate the command chain grid and load the selected command into the precondition/action editor.
     */
    private void populateCommandChain() {
        // Get the command chain and populate the grid
        currentCommandChain = null;

        if (commandId != null && !commandId.isEmpty()) {
            currentCommandChain = commandProviderData.getAvailableCommands().get(commandId);
            if (currentCommandChain != null && !currentCommandChain.getCommands().isEmpty()) {
                // Populate the grid with all commands in the chain
                // Create a data provider with explicit identity based on Command ID
                ListDataProvider<CommandData> dataProvider = new ListDataProvider<>(currentCommandChain.getCommands());
                commandChainGrid.setDataProvider(dataProvider);

                // Select the command at the current index (or first if index is out of bounds)
                if (selectedCommandIndex < 0 || selectedCommandIndex >= currentCommandChain.getCommands().size()) {
                    selectedCommandIndex = 0;
                }
                commandData = currentCommandChain.getCommands().get(selectedCommandIndex);
                commandChainGrid.select(commandData);
            } else {
                // No commands in the chain yet
                commandChainGrid.setDataProvider(new ListDataProvider<>(java.util.Collections.emptyList()));
            }
        } else {
            // Creating a new command - no chain yet
            commandChainGrid.setDataProvider(new ListDataProvider<>(java.util.Collections.emptyList()));
        }

        // Show the precondition/action editor for the selected command (or an empty command for the new-command path)
        showRowsOf(commandData != null ? commandData : new CommandData());
    }

    /** Shows the command's rows: the edited ones if the author changed them earlier in this visit. */
    private void showRowsOf(CommandData aCommand) {
        keepShownRows();
        shownCommand = aCommand;
        preconditionActionEditor.setCommand(keptRows.getOrDefault(aCommand, aCommand));
    }

    private void keepShownRows() {
        if (shownCommand != null) {
            CommandData rows = new CommandData();
            preconditionActionEditor.saveToCommand(rows);
            keptRows.put(shownCommand, rows);
        }
    }

    private void forgetKeptRows() {
        keptRows.clear();
        shownCommand = null;
    }

    /**
     * Move a command within the chain by the given offset (-1 for up, +1 for down),
     * refreshing the grid and keeping the moved command selected.
     */
    private void moveCommandInChain(CommandData commandToMove, int delta) {
        if (currentCommandChain == null) {
            return;
        }
        CommandChains.move(currentCommandChain, commandToMove, delta).ifPresent(newIndex -> {
            // Refresh the grid to reflect the new order, keeping the moved command selected
            commandChainGrid.setDataProvider(new ListDataProvider<>(currentCommandChain.getCommands()));
            selectedCommandIndex = newIndex;
            commandChainGrid.select(commandToMove);
            lifecycle.markChanged();
        });
    }

    /**
     * Delete a command from the command chain.
     * Handles edge cases like deleting the last command or currently selected command.
     */
    void deleteCommandFromChain(CommandData commandToDelete) {
        if (currentCommandChain == null || commandToDelete == null) {
            return;
        }

        keptRows.remove(commandToDelete);
        if (commandToDelete == shownCommand) {
            shownCommand = null;
        }
        if (CommandChains.remove(commandProviderData, commandId, commandToDelete)) {
            // The chain is gone with its last command. The trigger fields are blanked, so the required verb keeps
            // Save disabled until the author picks a new trigger - otherwise Save would create a content-free
            // command under the deleted command's trigger.
            commandChainGrid.setDataProvider(new ListDataProvider<>(java.util.Collections.emptyList()));
            commandData = null;
            commandId = null;
            currentCommandChain = null;
            selectedCommandIndex = -1;
            cvm = new CommandViewModel(newTrigger());
            lifecycle.replaceBean(cvm);
            fixTriggerToItem();
            forgetKeptRows();
            showRowsOf(new CommandData());
        } else {
            // Refresh the grid with remaining commands
            ListDataProvider<CommandData> dataProvider = new ListDataProvider<>(currentCommandChain.getCommands());
            commandChainGrid.setDataProvider(dataProvider);

            // Adjust selectedCommandIndex if needed
            if (selectedCommandIndex >= currentCommandChain.getCommands().size()) {
                selectedCommandIndex = currentCommandChain.getCommands().size() - 1;
            }
            if (selectedCommandIndex < 0) {
                selectedCommandIndex = 0;
            }

            // Select the new command at the adjusted index
            commandData = currentCommandChain.getCommands().get(selectedCommandIndex);
            commandChainGrid.select(commandData);

            // Show the precondition/action editor for the newly selected command
            showRowsOf(commandData);
        }

        lifecycle.markChanged();
    }
}
