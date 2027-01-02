package com.pdg.adventure.view.command;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.ResetBackSaveView;
import com.pdg.adventure.view.support.RouteIds;

/** What Reset brings back in the command chain editor: the order and the commands of the chain, and their rows. */
class CommandEditorViewResetTest extends BrowserlessTest {

    private final CommandProviderData table = new CommandProviderData();
    private AdventureService adventureService;
    private CommandData first;
    private CommandData second;
    private CommandData third;
    private String chainId;
    private CommandEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        AdventureAccessService accessService = mock(AdventureAccessService.class);
        UserData user = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));

        VocabularyData vocabulary = new VocabularyData();
        Word go = vocabulary.createWord("go", Word.Type.VERB);
        LocationData location = TestSupporter.createLocation("location-1");
        location.setCommandProviderData(table);
        AdventureData adventure = TestSupporter.createAdventure("adventure-1", vocabulary, location);
        first = addCommand(go, "score");
        second = addCommand(go, "lives");
        third = addCommand(go, "gold");
        chainId = table.findChainIdContaining(first).orElseThrow();

        when(accessService.findEditableAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        view = new CommandEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(""));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "location-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), chainId)));
        view.beforeEnter(event);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reset_undoesAMove() {
        move(first, 1);
        assertThat(chain()).containsExactly(second, first, third);

        reset();

        assertThat(chain()).containsExactly(first, second, third);
        assertThat(shownInGrid()).containsExactly(first, second, third);
        assertThat(grid().asSingleSelect().getValue()).as("the moved command stays selected").isSameAs(first);
        assertThat(isDirty()).isFalse();
    }

    @Test
    void reset_undoesADelete() {
        view.deleteCommandFromChain(second);

        reset();

        assertThat(chain()).containsExactly(first, second, third);
        assertThat(shownInGrid()).containsExactly(first, second, third);
        assertThat(isDirty()).isFalse();
    }

    @Test
    void reset_undoesDeletingTheWholeChain() {
        List.of(first, second, third).forEach(view::deleteCommandFromChain);
        assertThat(table.getAvailableCommands()).isEmpty();

        reset();

        assertThat(table.getAvailableCommands()).containsOnlyKeys(chainId);
        assertThat(chain()).containsExactly(first, second, third);
        assertThat(shownInGrid()).containsExactly(first, second, third);
        assertThat(view.getVerbSelector().getValue().getText()).isEqualTo("go");
        assertThat(shownVariable().getValue()).isEqualTo("score");
        assertThat(isDirty()).isFalse();
    }

    @Test
    void afterAReset_theChainCanBeChangedAndResetAgain() {
        move(first, 1);
        reset();
        move(third, -1);
        view.deleteCommandFromChain(first);

        reset();

        assertThat(chain()).containsExactly(first, second, third);
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the command")
    void afterAFailedSave_resetBringsBackWhatThatSaveHadWritten() {
        shownVariable().setValue("health");
        move(first, 1);
        failToSave();

        shownVariable().setValue("wealth");
        assertThat(variableOf(first)).as("an edit waits for the next save").isEqualTo("health");
        view.deleteCommandFromChain(third);
        reset();

        assertThat(chain()).containsExactly(second, first, third);
        assertThat(shownVariable().getValue()).isEqualTo("health");
        assertThat(variableOf(first)).isEqualTo("health");
        assertThat(isDirty()).as("still not saved").isTrue();
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the command")
    void afterAFailedSave_undoingTheDeletionOfTheWholeChainStillCountsAsUnsaved() {
        shownVariable().setValue("health");
        failToSave();
        List.of(first, second, third).forEach(view::deleteCommandFromChain);

        reset();

        assertThat(chain()).containsExactly(first, second, third);
        assertThat(variableOf(first)).isEqualTo("health");
        assertThat(isDirty()).as("still not saved").isTrue();
    }

    private CommandData addCommand(Word aVerb, String aVariable) {
        CommandData command = new CommandData(new CommandDescriptionData(aVerb, null, null));
        command.setActions(new ArrayList<>(List.of(new SetVariableActionData(aVariable, 1))));
        table.add(command);
        return command;
    }

    private List<CommandData> chain() {
        return table.getAvailableCommands().get(chainId).getCommands();
    }

    private void move(CommandData aCommand, int aDelta) {
        ReflectionTestUtils.invokeMethod(view, "moveCommandInChain", aCommand, aDelta);
    }

    private void failToSave() {
        doThrow(new IllegalStateException("no connection")).when(adventureService).saveAdventureData(any());
        assertThat(view.save()).isFalse();
    }

    private void reset() {
        Button reset = only(ResetBackSaveView.class).getReset();
        assertThat(reset.isEnabled()).isTrue();
        reset.click();
        assertThat(reset.isEnabled()).isFalse();
    }

    private boolean isDirty() {
        BeforeLeaveEvent event = mock(BeforeLeaveEvent.class);
        view.beforeLeave(event);
        return !mockingDetails(event).getInvocations().isEmpty();
    }

    @SuppressWarnings("unchecked")
    private Grid<CommandData> grid() {
        return only(Grid.class);
    }

    private List<CommandData> shownInGrid() {
        return grid().getListDataView().getItems().toList();
    }

    private VariableNameSelector shownVariable() {
        return only(VariableNameSelector.class);
    }

    private <T extends Component> T only(Class<T> aType) {
        List<T> found = descendants(view).filter(aType::isInstance).map(aType::cast).toList();
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private static Stream<Component> descendants(Component aComponent) {
        return aComponent.getChildren().flatMap(child -> Stream.concat(Stream.of(child), descendants(child)));
    }

    private static String variableOf(CommandData aCommand) {
        return ((SetVariableActionData) aCommand.getActions().getFirst()).getVariableName();
    }
}
