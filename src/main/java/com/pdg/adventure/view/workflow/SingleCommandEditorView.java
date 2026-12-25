package com.pdg.adventure.view.workflow;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;

import java.util.List;
import java.util.Optional;

import static com.pdg.adventure.model.Word.Type.*;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.command.CommandViewModel;
import com.pdg.adventure.view.command.PreconditionActionEditor;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.VocabularyPicker;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;

/**
 * Single-command editor page, shared by {@link WorkflowTwoEntryEditorView} (Workflow II),
 * {@link WorkflowOneEntryEditorView} (Workflow I),
 * {@link ResponseCommandEditorView} (Responses) and {@link SubWorkflowEntryEditorView}
 * (sub-workflows) - the page-nav counterpart to
 * {@link CommandListEditorView}, which lists all commands of one type. Unlike
 * {@code com.pdg.adventure.view.command.CommandEditorView}, there is no command-chain concept
 * here: each of the {@code WorkflowData} lists this edits is flat, so a command is looked
 * up directly by its own stable id, no chain indirection needed.
 */
public class SingleCommandEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final String itemLabel;
    private final SerializableFunction<WorkflowData, List<CommandData>> listAccessor;
    private final Class<? extends Component> listViewClass;

    private final EditorLifecycle<CommandViewModel> lifecycle;
    private final VocabularyPicker verbSelector;
    private final VocabularyPicker adjectiveSelector;
    private final VocabularyPicker nounSelector;
    private final boolean offersWildcardNoun;
    private final Span preconditionAndActionHolder;
    private PreconditionActionEditor preconditionActionEditor;
    // Only Workflow II is run by a click on the picture or by a timeout, so CLICKED and TIMEOUT are offered only there
    // and in a sub-workflow, which Workflow II may call.
    private final boolean offersClickedAndTimeout;
    // Workflow I and II run every entry, whatever was typed, so Do All has no command to repeat there.
    private final boolean offersDoAll;

    private transient String commandId;
    private String pageTitle;
    private AdventureData adventureData;
    private WorkflowData workflowData;
    private transient CommandData commandData;

    protected SingleCommandEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService,
                                       String anItemLabel, CommandListType aCommandListType,
                                       SerializableFunction<WorkflowData, List<CommandData>> aListAccessor,
                                       Class<? extends Component> aListViewClass) {
        adventureService = anAdventureService;
        accessService = anAccessService;
        itemLabel = anItemLabel;
        listAccessor = aListAccessor;
        listViewClass = aListViewClass;
        lifecycle = new EditorLifecycle<>(CommandViewModel.class, "the " + anItemLabel);
        offersWildcardNoun = aCommandListType == CommandListType.RESPONSE
                             || aCommandListType == CommandListType.SUB_WORKFLOW;
        offersClickedAndTimeout = aCommandListType == CommandListType.WORKFLOW_TWO
                                  || aCommandListType == CommandListType.SUB_WORKFLOW;
        offersDoAll = aCommandListType != CommandListType.WORKFLOW_ONE
                      && aCommandListType != CommandListType.WORKFLOW_TWO;

        Span helpText = new Span(helpTextFor(aCommandListType));
        helpText.getStyle().set("font-style", "italic").set("color", "var(--lumo-secondary-text-color)");

        verbSelector = new VocabularyPickerField("Verb", "You may filter on verbs.");
        adjectiveSelector = new VocabularyPickerField("Adjective", "You may filter on adjectives.");
        nounSelector = new VocabularyPickerField("Noun", "You may filter on nouns.");
        // A Response is matched against what the player typed, so only there a verb is mandatory.
        setUpBinding(aCommandListType == CommandListType.RESPONSE);

        HorizontalLayout commandFieldsRow = new HorizontalLayout(verbSelector, adjectiveSelector, nounSelector);

        setUpLifecycle();

        preconditionAndActionHolder = new Span();
        VerticalLayout editorSection = new VerticalLayout(new NativeLabel("Preconditions & Actions"),
                                                           preconditionAndActionHolder);

        setSizeFull();
        setMargin(true);
        setPadding(true);
        add(helpText, commandFieldsRow, editorSection, lifecycle.buttons());
    }

    /** For a list that is not one of {@code WorkflowData}'s own: the subclass overrides {@link #commands()}. */
    protected SingleCommandEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService,
                                      String anItemLabel, CommandListType aCommandListType,
                                      Class<? extends Component> aListViewClass) {
        this(anAdventureService, anAccessService, anItemLabel, aCommandListType, null, aListViewClass);
    }

    private static String helpTextFor(CommandListType aCommandListType) {
        if (aCommandListType == CommandListType.SUB_WORKFLOW) {
            return "The words are matched when the table is called from a typed command, and ignored when it is " +
                   "called from Workflow I or II. All three are optional.";
        }
        if (aCommandListType == CommandListType.RESPONSE) {
            return "The words are matched against what the player types. The verb is required; adjective and noun " +
                   "are optional.";
        }
        return "Entering verb / adjective / noun combos here is optional " +
               "and serves only as a hint for you. They are not evaluated against the player's input.";
    }

    private void setUpBinding(boolean aVerbIsRequired) {
        final Binder<CommandViewModel> binder = lifecycle.binder();
        Binder.BindingBuilder<CommandViewModel, Word> verbBinding = binder.forField(verbSelector);
        if (aVerbIsRequired) {
            verbBinding = verbBinding.asRequired("Verb is required")
                                     .withValidator(word -> word != null && !word.getText().isEmpty(),
                                                    "Please select a verb with text");
        }
        verbBinding.bind(CommandViewModel::getVerb, CommandViewModel::setVerb);
        binder.forField(adjectiveSelector).bind(CommandViewModel::getAdjective, CommandViewModel::setAdjective);
        binder.forField(nounSelector).bind(CommandViewModel::getNoun, CommandViewModel::setNoun);
    }

    /** Unlike the command editor, this one checks the action editors all the time, as Save is enabled. */
    private void setUpLifecycle() {
        lifecycle.buttons().getSave().setText("Save " + itemLabel);
        lifecycle.onBack(() -> adventureData == null
                ? null
                : new EditorLifecycle.BackTarget(listViewClass, routeParameters(null)));
        lifecycle.alsoValidWhen(() -> preconditionActionEditor != null && preconditionActionEditor.validate());
        lifecycle.onSave(this::store);
        lifecycle.onSaved(lifecycle::back);
        lifecycle.onReset(() -> preconditionActionEditor.setCommand(commandData != null ? commandData : new CommandData()));
    }

    /** The route parameters of this screen, or of the list it came from for {@code null}. */
    protected RouteParameters routeParameters(String aCommandIdOrNull) {
        RouteParam adventure = new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId());
        return aCommandIdOrNull == null
                ? new RouteParameters(adventure)
                : new RouteParameters(adventure, new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandIdOrNull));
    }

    /**
     * Reads further route parameters before the entry is shown.
     *
     * @return {@code false} if the event was forwarded elsewhere and there is nothing to show
     */
    protected boolean readFurtherRouteParameters(BeforeEnterEvent anEvent, AdventureData anAdventureData) {
        return true;
    }

    /**
     * Package-private for testing: saves as the Save button does. Driving Save through the real verb/adjective/noun
     * {@code ComboBox} fields is unreliable under {@code BrowserlessTest} (see {@link #getVerbSelector()}), so tests
     * call this directly instead of clicking the Save button.
     *
     * @return whether the save actually happened (false on a validation failure, as the button click does nothing then)
     */
    boolean persistCommand() {
        return lifecycle.save();
    }

    // Repeatable: an entry already in the list is not added again.
    private void store(CommandViewModel aModel) {
        commandData.setCommandDescription(aModel.getData());
        preconditionActionEditor.saveToCommand(commandData);
        if (!commands().contains(commandData)) {
            commands().add(commandData);
        }
        adventureService.saveAdventureData(adventureData);
    }

    /** The list the edited entry belongs to; a new entry is added to its end. */
    protected List<CommandData> commands() {
        return listAccessor.apply(workflowData);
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
        Optional<String> optionalCommandId = event.getRouteParameters().get(RouteIds.COMMAND_ID.getValue());
        commandId = optionalCommandId.map(AdventureRouteResolver::decodeRouteParam).orElse(null);
        populate(resolvedAdventure.get());
    }

    private void populate(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        workflowData = adventureData.getWorkflowData();

        if (preconditionActionEditor == null) {
            preconditionActionEditor = new PreconditionActionEditor(adventureData, offersClickedAndTimeout, offersDoAll);
            preconditionActionEditor.setOnChange(lifecycle::markChanged);
            preconditionAndActionHolder.add(preconditionActionEditor);
        }

        commandData = (commandId != null && !commandId.isEmpty())
                ? commands().stream().filter(cmd -> commandId.equals(cmd.getId())).findFirst().orElse(null)
                : null;

        CommandDescriptionData commandDescriptionData;
        if (commandData != null) {
            commandDescriptionData = commandData.getCommandDescription();
            String words = DescriptionTexts.getDescriptionText(commandDescriptionData);
            pageTitle = "Edit " + itemLabel + (words.isEmpty() ? "" : ": " + words);
        } else {
            commandData = new CommandData();
            commandDescriptionData = commandData.getCommandDescription();
            pageTitle = "New " + itemLabel;
        }

        VocabularyData vocabularyData = adventureData.getVocabularyData();
        if (offersWildcardNoun) {
            // Persisted with the adventure on save, like any word an author creates.
            vocabularyData.ensureWildcardNoun();
        }
        verbSelector.populate(vocabularyData.getRootWords(VERB));
        adjectiveSelector.populate(vocabularyData.getRootWords(ADJECTIVE));
        nounSelector.populate(vocabularyData.getRootWords(NOUN));

        preconditionActionEditor.setCommand(commandData);
        lifecycle.load(new CommandViewModel(commandDescriptionData));
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        lifecycle.beforeLeave(event);
    }

    /** Test seam: exposes the verb picker so tests can assert vocabulary reached it and check
     * its required-ness without relying on ComboBox setValue()/getValue(), which is unreliable
     * under BrowserlessTest. */
    VocabularyPicker getVerbSelector() {
        return verbSelector;
    }

    /** Test seam: exposes the noun picker so tests can assert which words it offers. */
    VocabularyPicker getNounSelector() {
        return nounSelector;
    }
}
