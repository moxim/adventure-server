package com.pdg.adventure.view.workflow;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ExecutedJavaScript;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashMap;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.view.command.action.ActionSelectorProbe;
import com.pdg.adventure.view.command.action.ActionSelector;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.view.command.VariableNameSelector;
import com.pdg.adventure.view.command.condition.ConditionSelector;
import com.pdg.adventure.view.command.condition.ConditionSelectorProbe;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

class WorkflowTwoEntryEditorViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private WorkflowTwoEntryEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new WorkflowTwoEntryEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static AdventureData adventureWithOneWorkflowCommand() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setTitle("The Demo");
        adventure.setLocationData(new HashMap<>());
        WorkflowData workflowData = new WorkflowData();
        workflowData.getCommands().add(new CommandData(new CommandDescriptionData("shiver||")));
        adventure.setWorkflowData(workflowData);
        return adventure;
    }

    private static BeforeEnterEvent eventWithParams(RouteParam... params) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params));
        return event;
    }

    @Test
    void beforeEnter_noCommandId_startsANewCommand() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        assertThat(view.getPageTitle()).isEqualTo("New Workflow II entry");
    }

    @Test
    void beforeEnter_existingCommandId_loadsItForEditing() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        CommandData existing = adventure.getWorkflowData().getCommands().getFirst();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), existing.getId())));

        assertThat(view.getPageTitle()).isEqualTo("Edit Workflow II entry: shiver");
    }

    @Test
    void beforeEnter_entryWithoutAnyWord_hasATitleWithoutAColon() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        CommandData wordless = new CommandData(new CommandDescriptionData("||"));
        adventure.getWorkflowData().getCommands().add(wordless);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), wordless.getId())));

        assertThat(view.getPageTitle()).isEqualTo("Edit Workflow II entry");
    }

    @Test
    void beforeEnter_unknownCommandId_fallsBackToANewCommand() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), "does-not-exist")));

        assertThat(view.getPageTitle()).isEqualTo("New Workflow II entry");
    }

    @Test
    void beforeEnter_populatesVocabularyPickers_fromAdventureVocabulary() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        VocabularyData vocabulary = new VocabularyData();
        vocabulary.createWord("shiver", Word.Type.VERB);
        adventure.setVocabularyData(vocabulary);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        assertThat(view.getVerbSelector().getListDataView().getItems().toList())
                .extracting(Word::getText)
                .contains("shiver");
    }

    @Test
    void verbSelector_notRequired_forAProcessCommand() {
        assertThat(view.getVerbSelector().isRequired()).isFalse();
    }

    @Test
    void saveButton_startsDisabled() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        Button saveButton = find(Button.class, view).withText("Save Workflow II entry").single();
        assertThat(saveButton.isEnabled()).isFalse();
    }

    @Test
    void saveCommand_newCommand_addsItToWorkflowDataAndPersists() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        VocabularyData vocabulary = new VocabularyData();
        vocabulary.createWord("wait", Word.Type.VERB);
        adventure.setVocabularyData(vocabulary);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        Word wait = view.getVerbSelector().getListDataView().getItems()
                .filter(w -> "wait".equals(w.getText())).findFirst().orElseThrow();
        view.getVerbSelector().setValue(wait);

        view.persistCommand();

        assertThat(adventure.getWorkflowData().getCommands()).hasSize(2);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void saveCommand_thenBeforeLeave_doesNotShowTheUnsavedChangesGuard() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        CommandData existing = adventure.getWorkflowData().getCommands().getFirst();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), existing.getId())));

        view.persistCommand();

        BeforeLeaveEvent leaveEvent = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaveEvent);
        verify(leaveEvent, never()).postpone();
    }

    @Test
    void saveCommand_existingCommand_doesNotDuplicateIt() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        CommandData existing = adventure.getWorkflowData().getCommands().getFirst();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), existing.getId())));

        view.persistCommand();

        assertThat(adventure.getWorkflowData().getCommands()).hasSize(1);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void saveCommand_withoutVerb_savesTheEntry() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        assertThat(view.persistCommand()).isTrue();
        assertThat(adventure.getWorkflowData().getCommands()).hasSize(2);
    }

    @Test
    void conditionSelector_offersClicked_forWorkflowTwo() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        ConditionSelector selector = find(ConditionSelector.class, view).single();
        assertThat(ConditionSelectorProbe.labels(selector)).contains(ConditionSelectorProbe.CLICKED_LABEL);
    }

    @Test
    void reset_afterChangingAnActionsArgument_bringsBackTheStoredArgument() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        CommandData existing = adventure.getWorkflowData().getCommands().getFirst();
        SetVariableActionData stored = new SetVariableActionData("score", 1);
        existing.getActions().add(stored);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), existing.getId())));

        find(VariableNameSelector.class, view).single().setValue("lives");
        test(find(Button.class, view).withText("Reset").single()).click();

        assertThat(find(VariableNameSelector.class, view).single().getValue()).isEqualTo("score");
        assertThat(stored.getVariableName()).isEqualTo("score");
        assertThat(existing.getActions()).containsExactly(stored);
    }

    @Test
    void escape_leavesOnce() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        ExecutedJavaScript sentByEscape = ExecutedJavaScript.capture();

        fireShortcut(Key.ESCAPE);

        assertThat(sentByEscape.getExecutions())
                .filteredOn(execution -> execution.getExpression().contains("stepBackTo"))
                .hasSize(1);
    }

    @Test
    void doAll_isNotOffered_becauseNothingWasTyped() {
        AdventureData adventure = adventureWithOneWorkflowCommand();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));

        assertThat(ActionSelectorProbe.labels(find(ActionSelector.class, view).single()))
                .doesNotContain(ActionSelectorProbe.DO_ALL_LABEL);
    }
}
