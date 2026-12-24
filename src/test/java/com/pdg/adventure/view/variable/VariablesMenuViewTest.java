package com.pdg.adventure.view.variable;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.variable.VariablesMenuView.VariableRow;

class VariablesMenuViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private VariablesMenuView view;
    private AdventureData adventure;
    private VocabularyData vocabulary;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        vocabulary = new VocabularyData();
        adventure = TestSupporter.createAdventure("adv-1", vocabulary, TestSupporter.createLocation("hall"));
        adventure.setTitle("The Demo");
        adventure.getVariableData().getVariables().clear();
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view = new VariablesMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void enter() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        view.beforeEnter(event);
    }

    private void useVariableInResponse(String aName) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.addAction(new SetVariableActionData(aName, 1));
        adventure.getWorkflowData().getInterceptorCommands().add(command);
    }

    @Test
    void theTitleNamesTheAdventure() {
        enter();

        assertThat(view.getPageTitle()).isEqualTo("Variables for The Demo");
    }

    @Test
    void rowsListStoredAndCommandOnlyVariables_withoutTheEnginesOwn() {
        adventure.getVariableData().addVariable("score", 5);
        adventure.getVariableData().addVariable("TURNS", 0);
        useVariableInResponse("lives");
        enter();

        assertThat(view.rows()).containsExactly(new VariableRow("lives", null, 1),
                                                new VariableRow("score", 5, 0));
    }

    @Test
    void rowsCountEveryPlaceThatNamesTheVariable() {
        adventure.getVariableData().addVariable("score", 5);
        useVariableInResponse("score");
        CommandData command = TestSupporter.createCommand("other", vocabulary);
        EqualsConditionData condition = new EqualsConditionData();
        condition.setVariableName("score");
        command.getPreConditions().add(condition);
        adventure.getWorkflowData().getCommands().add(command);
        enter();

        assertThat(view.rows()).singleElement().extracting(VariableRow::usageCount).isEqualTo(2);
    }

    @Test
    void unusedVariables_areTheStoredOnesNoCommandNames() {
        adventure.getVariableData().addVariable("score", 5);
        adventure.getVariableData().addVariable("lives", 3);
        useVariableInResponse("score");
        enter();

        assertThat(view.unusedVariables()).containsExactly("lives");
    }

    @Test
    void confirmingDelete_removesTheVariableAndSaves() {
        adventure.getVariableData().addVariable("lives", 3);
        enter();

        view.list().requestDelete(new VariableRow("lives", 3, 0));
        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        test(dialog).confirm();

        assertThat(adventure.variableNames()).doesNotContain("lives");
        verify(adventureService).saveAdventureData(adventure);
        assertThat(view.rows()).isEmpty();
    }

    @Test
    void removingTheUnused_leavesTheUsedOnes() {
        adventure.getVariableData().addVariable("score", 5);
        adventure.getVariableData().addVariable("lives", 3);
        useVariableInResponse("score");
        enter();

        ConfirmDialog dialog = view.buildRemoveUnusedDialog(view.unusedVariables());
        UI.getCurrent().add(dialog);
        dialog.open();
        test(dialog).confirm();

        assertThat(adventure.variableNames()).containsExactly("score");
    }

    @Test
    void theRemoveUnusedDialogNamesTheVariables() {
        adventure.getVariableData().addVariable("lives", 3);
        enter();

        assertThat(view.buildRemoveUnusedDialog(view.unusedVariables()).getElement().getProperty("message"))
                .contains("lives");
    }

    @Test
    void aUsedEntry_isNotDeletedAndSaysWhy() {
        useVariableInResponse("lives");
        enter();

        view.list().requestDelete(new VariableRow("lives", null, 1));

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Cannot delete variable 'lives' because it is still named 1 time(s). "
                           + "Please remove those references first.");
        verify(adventureService, never()).saveAdventureData(any());
    }
}
