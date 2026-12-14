package com.pdg.adventure.view.command;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Unit tests for CommandEditorView business logic.
 * Tests focus on validation, data population, and state management
 * without requiring full Vaadin UI context.
 */
@ExtendWith(MockitoExtension.class)
class CommandEditorViewTest {

    @Mock
    private AdventureService adventureService;
    @Mock
    private ItemService itemService;
    @Mock
    private AdventureAccessService accessService;

    private CommandEditorView view;
    private AdventureData adventureData;
    private LocationData locationData;
    private VocabularyData vocabularyData;
    private CommandProviderData commandProviderData;

    @BeforeEach
    void setUp() {
        // Create test data
        adventureData = new AdventureData();
        adventureData.setId("adventure-1");

        locationData = new LocationData();
        locationData.setId("location-1");
        locationData.setDescriptionData(new DescriptionData("Test Location", "A test location"));

        // Create vocabulary
        vocabularyData = new VocabularyData();
        Word go = new Word("go", Word.Type.VERB);
        Word take = new Word("take", Word.Type.VERB);
        Word north = new Word("north", Word.Type.NOUN);
        Word sword = new Word("sword", Word.Type.NOUN);
        Word golden = new Word("golden", Word.Type.ADJECTIVE);
        vocabularyData.addWord(go);
        vocabularyData.addWord(take);
        vocabularyData.addWord(north);
        vocabularyData.addWord(sword);
        vocabularyData.addWord(golden);
        adventureData.setVocabularyData(vocabularyData);

        // Create command provider with available commands
        commandProviderData = new CommandProviderData();
        Map<String, CommandChainData> availableCommands = new HashMap<>();

        CommandChainData goNorthChain = new CommandChainData();
        availableCommands.put("go||north", goNorthChain);

        CommandChainData takeSwordChain = new CommandChainData();
        availableCommands.put("take|golden|sword", takeSwordChain);

        commandProviderData.setAvailableCommands(availableCommands);
        locationData.setCommandProviderData(commandProviderData);

        Map<String, LocationData> locations = new HashMap<>();
        locations.put(locationData.getId(), locationData);
        adventureData.setLocationData(locations);

        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /** Location-scoped beforeEnter: no ITEM_ID, optional COMMAND_ID. */
    private void enterWithCommandId(String aCommandId) {
        RouteParam[] params = aCommandId == null
                ? new RouteParam[] {
                        new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                        new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId())}
                : new RouteParam[] {
                        new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                        new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                        new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandId)};
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(""));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params));
        when(accessService.findAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        view.beforeEnter(event);
    }

    @Test
    void constructor_shouldCreateViewWithAllComponents() {
        // when
        view = new CommandEditorView(adventureService, itemService, accessService);

        // then
        assertThat(view).isNotNull();
    }

    @Test
    void setData_shouldPopulateAdventureAndLocationData() {
        // given
        view = new CommandEditorView(adventureService, itemService, accessService);

        // when
        enterWithCommandId(null);

        // then
        // View should be populated with data
        // No exceptions should be thrown
        assertThat(view).isNotNull();
    }

    @Test
    void getPageTitle_shouldReturnNullBeforeRouteEnter() {
        // given
        view = new CommandEditorView(adventureService, itemService, accessService);

        // when
        String title = view.getPageTitle();

        // then
        assertThat(title).isNull();
    }

    @Test
    void loadingExistingCommandWithAction_buildsEditorWithoutThrowing() {
        // Regression: opening an existing command whose first action is a real action must build
        // the action editor without throwing. Drives setData -> (lazy) PreconditionActionEditor ->
        // setCommand -> ActionListEditor.setActions -> ActionEditorFactory.createEditor(action,
        // adventureData) -> buildUI() -- the chain that previously NPE'd on a null adventureData.
        Word go = vocabularyData.getWords().stream()
                .filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream()
                .filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();

        CommandDescriptionData commandDescription = new CommandDescriptionData();
        commandDescription.setVerb(go);
        commandDescription.setNoun(north);

        MovePlayerActionData moveAction = new MovePlayerActionData();
        moveAction.setLocationId("location-1");

        CommandData commandWithAction = new CommandData();
        commandWithAction.setCommandDescription(commandDescription);
        commandWithAction.addAction(moveAction);
        commandProviderData.add(commandWithAction);
        String chainId = commandProviderData.findChainIdContaining(commandWithAction).orElseThrow();

        view = new CommandEditorView(adventureService, itemService, accessService);

        assertThatCode(() -> enterWithCommandId(chainId))
                .doesNotThrowAnyException();
        // and: the existing chain was actually found and loaded, not silently treated as new
        assertThat(view.getPageTitle()).startsWith("Edit Command:");
    }

    @Test
    void commandChainGridLabels_useFriendlyText_notInternalClassNames() {
        // given: a command with two actions (Message, Message) and two preconditions (Worn, Worn),
        // added to the provider so setData() loads it by its chain id and builds the formatter.
        Word go = vocabularyData.getWords().stream()
                .filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream()
                .filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();

        CommandDescriptionData description = new CommandDescriptionData();
        description.setVerb(go);
        description.setNoun(north);

        MessageActionData message = new MessageActionData();
        message.setMessageId("welcome");
        WornConditionData worn = new WornConditionData();
        worn.setThingId("cloak-id");

        CommandData command = new CommandData();
        command.setCommandDescription(description);
        MessageActionData secondMessage = new MessageActionData();
        secondMessage.setMessageId("farewell");
        WornConditionData secondWorn = new WornConditionData();
        secondWorn.setThingId("hat-id");
        command.addAction(message);
        command.addAction(secondMessage);
        command.getPreConditions().add(worn);
        command.getPreConditions().add(secondWorn);
        commandProviderData.add(command);
        String chainId = commandProviderData.findChainIdContaining(command).orElseThrow();

        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(chainId);

        // when
        List<String> actionLabels = view.actionLabels(command);
        List<String> preconditionLabels = view.preconditionLabels(command);

        // then: the grid lists every action and precondition as human-readable text, never internal *Data class names
        assertThat(actionLabels).hasSize(2).allSatisfy(l -> assertThat(l).doesNotContain("ActionData").startsWith("MESSAGE"));
        assertThat(preconditionLabels).hasSize(2).allSatisfy(l -> assertThat(l).doesNotContain("ConditionData").startsWith("WORN"));
    }

    @Test
    void commandChainGrid_hasPreconditionsAndActionsColumns() throws Exception {
        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(null);

        Field gridField = AbstractCommandEditorView.class.getDeclaredField("commandChainGrid");
        gridField.setAccessible(true);
        Grid<?> chainGrid = (Grid<?>) gridField.get(view);

        assertThat(chainGrid.getColumns().stream().map(Grid.Column::getHeaderText))
                .containsExactly("Preconditions", "Actions");
    }

    @Test
    void editingOneCommandsTriggerInAMultiCommandChain_keepsItsSiblings() throws Exception {
        // given: two commands sharing one chain (same verb/noun -> same chain on add())
        Word go = vocabularyData.getWords().stream()
                .filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream()
                .filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();
        Word take = vocabularyData.getWords().stream()
                .filter(w -> "take".equals(w.getText())).findFirst().orElseThrow();

        CommandData first = new CommandData(new CommandDescriptionData(go, null, north));
        first.setActions(java.util.List.of(new MessageActionData()));
        CommandData second = new CommandData(new CommandDescriptionData(go, null, north));
        second.setActions(java.util.List.of(new MessageActionData()));
        commandProviderData.add(first);
        commandProviderData.add(second);
        String chainId = commandProviderData.findChainIdContaining(first).orElseThrow();

        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(chainId); // loads the chain; selects `first` (index 0) into the editor

        // when: the selected command's verb is changed (as if the user re-picked it) and saved
        Field cvmField = AbstractCommandEditorView.class.getDeclaredField("cvm");
        cvmField.setAccessible(true);
        CommandViewModel cvm = (CommandViewModel) cvmField.get(view);
        cvm.setVerb(take);

        Method swivelTheSaveButton = AbstractCommandEditorView.class.getDeclaredMethod("swivelTheSaveButton");
        swivelTheSaveButton.setAccessible(true);
        swivelTheSaveButton.invoke(view);

        // then: both commands are still in the SAME chain - the sibling wasn't dropped
        CommandChainData chain = commandProviderData.getAvailableCommands().get(chainId);
        assertThat(chain).isNotNull();
        assertThat(chain.getCommands()).hasSize(2);
        assertThat(chain.getCommands()).contains(second);
    }

    @Test
    void movingACommandInAChain_reordersTheChainAndKeepsItSelected() throws Exception {
        // given: three commands sharing one chain, in order [first, second, third]
        Word go = vocabularyData.getWords().stream()
                .filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream()
                .filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();

        CommandData first = new CommandData(new CommandDescriptionData(go, null, north));
        first.setActions(java.util.List.of(new MessageActionData()));
        CommandData second = new CommandData(new CommandDescriptionData(go, null, north));
        second.setActions(java.util.List.of(new MessageActionData()));
        CommandData third = new CommandData(new CommandDescriptionData(go, null, north));
        third.setActions(java.util.List.of(new MessageActionData()));
        commandProviderData.add(first);
        commandProviderData.add(second);
        commandProviderData.add(third);
        String chainId = commandProviderData.findChainIdContaining(first).orElseThrow();

        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(chainId); // loads the chain; selects `first` (index 0) into the editor

        Method moveCommandInChain = AbstractCommandEditorView.class.getDeclaredMethod(
                "moveCommandInChain", CommandData.class, int.class);
        moveCommandInChain.setAccessible(true);

        // when: moving `second` up
        moveCommandInChain.invoke(view, second, -1);

        // then: it swaps places with `first`
        CommandChainData chain = commandProviderData.getAvailableCommands().get(chainId);
        assertThat(chain.getCommands()).containsExactly(second, first, third);

        // when: moving the now-first `second` past the boundary (no-op)
        moveCommandInChain.invoke(view, second, -1);

        // then: the order is unchanged
        assertThat(chain.getCommands()).containsExactly(second, first, third);
    }

    @Test
    void deletingTheLastCommandInAChainThenSaving_doesNotResurrectABlankCommand() throws Exception {
        // given: a chain with exactly one command
        Word go = vocabularyData.getWords().stream()
                .filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream()
                .filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();

        CommandData only = new CommandData(new CommandDescriptionData(go, null, north));
        only.setActions(java.util.List.of(new MessageActionData()));
        commandProviderData.add(only);
        String chainId = commandProviderData.findChainIdContaining(only).orElseThrow();

        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(chainId); // loads the chain; selects `only` into the editor

        // when: the author deletes the only command in the chain (via the grid's context menu),
        // then clicks Save without picking a new trigger - exercised through validateSave, the
        // real Save-button entry point, so the required-verb validation gate is respected rather
        // than bypassed.
        Method deleteCommandFromChain = AbstractCommandEditorView.class.getDeclaredMethod(
                "deleteCommandFromChain", CommandData.class);
        deleteCommandFromChain.setAccessible(true);
        deleteCommandFromChain.invoke(view, only);

        Method validateSave = AbstractCommandEditorView.class.getDeclaredMethod(
                "validateSave", CommandProviderData.class);
        validateSave.setAccessible(true);
        validateSave.invoke(view, commandProviderData);

        // then: the chain is gone, and nothing new was created to replace it (no chain anywhere
        // in the map now contains a command with this trigger)
        assertThat(commandProviderData.getAvailableCommands()).doesNotContainKey(chainId);
        boolean anyChainHasGoNorth = commandProviderData.getAvailableCommands().values().stream()
                .flatMap(c -> c.getCommands().stream())
                .anyMatch(c -> c.getCommandDescription().getVerb() != null
                        && "go".equals(c.getCommandDescription().getVerb().getText()));
        assertThat(anyChainHasGoNorth).isFalse();
    }

    // ---- variables named by Set Variable / Random must be stored in the adventure document ----

    /** The adventure's variables as they were at the moment the adventure document was saved; null if never saved. */
    private Map<String, Integer> variablesWhenAdventureWasSaved;

    private void rememberVariablesWhenTheAdventureIsSaved() {
        doAnswer(invocation -> {
            variablesWhenAdventureWasSaved = new HashMap<>(adventureData.getVariableData().getVariables());
            return null;
        }).when(adventureService).saveAdventureData(adventureData);
    }

    /** Opens an existing command (go north) holding the given action in the editor, as the author does. */
    private void openCommandWith(ActionData... someActions) {
        Word go = vocabularyData.getWords().stream().filter(w -> "go".equals(w.getText())).findFirst().orElseThrow();
        Word north = vocabularyData.getWords().stream().filter(w -> "north".equals(w.getText())).findFirst().orElseThrow();
        CommandData command = new CommandData(new CommandDescriptionData(go, null, north));
        command.setActions(new java.util.ArrayList<>(List.of(someActions)));
        commandProviderData.add(command);
        view = new CommandEditorView(adventureService, itemService, accessService);
        enterWithCommandId(commandProviderData.findChainIdContaining(command).orElseThrow());
    }

    private void pressSave() throws Exception {
        Method validateSave = AbstractCommandEditorView.class.getDeclaredMethod("validateSave", CommandProviderData.class);
        validateSave.setAccessible(true);
        validateSave.invoke(view, commandProviderData);
    }

    @Test
    void savingACommandWithANewSetVariable_storesTheVariableInTheAdventureDocument() throws Exception {
        rememberVariablesWhenTheAdventureIsSaved();
        openCommandWith(new SetVariableActionData("abc", 19));

        pressSave();

        verify(adventureService).saveAdventureData(adventureData);
        assertThat(variablesWhenAdventureWasSaved).containsEntry("abc", 19);
    }

    @Test
    void savingACommandWithANewRandomVariable_storesItInTheAdventureDocumentWithZero() throws Exception {
        rememberVariablesWhenTheAdventureIsSaved();
        RandomActionData random = new RandomActionData();
        random.setVariableName("dice");
        openCommandWith(random);

        pressSave();

        verify(adventureService).saveAdventureData(adventureData);
        assertThat(variablesWhenAdventureWasSaved).containsEntry("dice", 0);
    }

    @Test
    void savingACommandThatNamesOnlyKnownVariables_doesNotSaveTheAdventure() throws Exception {
        adventureData.getVariableData().addVariable("machine", 3);
        openCommandWith(new SetVariableActionData("machine", 3));

        pressSave();

        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void savingACommand_doesNotOverwriteTheStoredStartValueOfAnExistingVariable() throws Exception {
        rememberVariablesWhenTheAdventureIsSaved();
        adventureData.getVariableData().addVariable("machine", 3);
        openCommandWith(new SetVariableActionData("machine", 9), new SetVariableActionData("abc", 1));

        pressSave();

        assertThat(variablesWhenAdventureWasSaved).containsEntry("machine", 3).containsEntry("abc", 1);
    }

    @Test
    void savingACommand_doesNotStoreNamesTheAuthorTypedButDidNotKeep() throws Exception {
        rememberVariablesWhenTheAdventureIsSaved();
        openCommandWith(new SetVariableActionData("abc", 19));
        // while editing, the action editors define every name the author picks, even one they later replace
        adventureData.getVariableData().getVariables().put("abx", 0);

        pressSave();

        assertThat(variablesWhenAdventureWasSaved).containsKey("abc").doesNotContainKey("abx");
    }
}
