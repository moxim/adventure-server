package com.pdg.adventure.view.workflow;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

class SubWorkflowsMenuViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private SubWorkflowsMenuView view;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setTitle("The Demo");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view = new SubWorkflowsMenuView(adventureService, accessService);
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

    private SubWorkflowData table(String aName, CommandData... someEntries) {
        SubWorkflowData subWorkflow = new SubWorkflowData();
        subWorkflow.setName(aName);
        subWorkflow.getCommands().addAll(List.of(someEntries));
        adventure.getWorkflowData().getSubWorkflows().add(subWorkflow);
        return subWorkflow;
    }

    private static CommandData calling(String aSpecification, SubWorkflowData... someTables) {
        CommandData command = new CommandData(new CommandDescriptionData(aSpecification));
        for (SubWorkflowData subWorkflow : someTables) {
            CallActionData call = new CallActionData();
            call.setSubWorkflowId(subWorkflow.getId());
            command.addAction(call);
        }
        return command;
    }

    private List<SubWorkflowData> tables() {
        return adventure.getWorkflowData().getSubWorkflows();
    }

    @SuppressWarnings("unchecked")
    private Grid<SubWorkflowData> grid() {
        return (Grid<SubWorkflowData>) (Grid<?>) find(Grid.class, view).single();
    }

    @Test
    void theScreen_hasItsTitleColumnsAndButtons() {
        enter();

        assertThat(view.getPageTitle()).isEqualTo("Sub-workflows for The Demo");
        assertThat(grid().getColumns()).extracting(Grid.Column::getHeaderText)
                                       .containsExactly("Name", "Entries", "Used by");
        assertThat(grid().getEmptyStateText()).isEqualTo("No sub-workflows yet. Create one to get started.");
        assertThat(find(Button.class, view).withText("Create").single()).isNotNull();
        assertThat(find(Button.class, view).withText("Back").single()).isNotNull();
    }

    @Test
    void theList_showsNameNumberOfEntriesAndEachCallerOnce_inAlphabeticalOrder() {
        SubWorkflowData wizard = table("wizard", new CommandData(new CommandDescriptionData("wave||")),
                                       new CommandData(new CommandDescriptionData("dig||")));
        table("Cellar");
        adventure.getWorkflowData().getCommands().add(calling("rest||", wizard, wizard));
        adventure.getWorkflowData().getCommands().add(calling("sing||", wizard));

        enter();

        var gridTester = test(grid());
        assertThat(gridTester.size()).isEqualTo(2);
        assertThat(gridTester.getCellText(0, 0)).isEqualTo("Cellar");
        assertThat(gridTester.getCellText(0, 1)).isEqualTo("0");
        assertThat(gridTester.getCellText(0, 2)).isEqualTo("–");
        assertThat(gridTester.getCellText(1, 0)).isEqualTo("wizard");
        assertThat(gridTester.getCellText(1, 1)).isEqualTo("2");
        assertThat(gridTester.getCellText(1, 2))
                .isEqualTo("Workflow II entry | Command: rest||; Workflow II entry | Command: sing||");
    }

    @Test
    void theList_showsCallersWithoutWords_apartWhenTheirActionsDiffer() {
        SubWorkflowData wizard = table("wizard");
        adventure.getWorkflowData().getCommands().add(calling("", wizard));
        CommandData greeting = calling("", wizard);
        MessageActionData message = new MessageActionData();
        message.setMessageId("greeting");
        greeting.getActions().addFirst(message);
        adventure.getWorkflowData().getCommands().add(greeting);

        enter();

        assertThat(test(grid()).getCellText(0, 2))
                .isEqualTo("Workflow II entry | Command: (no words): CALL wizard; "
                           + "Workflow II entry | Command: (no words): MESSAGE greeting, CALL wizard");
    }

    @Test
    void theHint_saysThatADoubleClickOpensTheTable() {
        enter();

        assertThat(find(Span.class, view).all()).extracting(Span::getText)
                                                .contains("Double-click a row to open the table")
                                                .doesNotContain("Double-click a row to edit");
    }

    @Test
    void create_storesTheTrimmedNameAndSaves() {
        enter();

        assertThat(view.create(" Wizard ")).isTrue();

        assertThat(tables()).extracting(SubWorkflowData::getName).containsExactly("Wizard");
        assertThat(test(grid()).size()).isEqualTo(1);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void create_refusesATakenOrBlankName() {
        enter();
        view.create("Wizard");

        assertThat(view.create("wizard")).isFalse();
        assertThat(view.create("  ")).isFalse();
        assertThat(view.create(null)).isFalse();

        assertThat(tables()).hasSize(1);
        verify(adventureService, times(1)).saveAdventureData(adventure);
    }

    @Test
    void rename_keepsTheIdAndAllowsItsOwnNameInAnotherCase() {
        SubWorkflowData wizard = table("wizard");
        String id = wizard.getId();
        enter();

        assertThat(view.rename(wizard, " Wizard ")).isTrue();

        assertThat(wizard.getName()).isEqualTo("Wizard");
        assertThat(wizard.getId()).isEqualTo(id);
        assertThat(tables()).containsExactly(wizard);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void rename_refusesAnothersNameOrABlankOne() {
        SubWorkflowData wizard = table("wizard");
        table("cellar");
        enter();

        assertThat(view.rename(wizard, "CELLAR")).isFalse();
        assertThat(view.rename(wizard, " ")).isFalse();

        assertThat(wizard.getName()).isEqualTo("wizard");
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void confirmDelete_ofACalledTable_showsTheCallersInsteadOfAskingToDelete() {
        SubWorkflowData wizard = table("wizard");
        adventure.getWorkflowData().getCommands().add(calling("rest||", wizard, wizard));
        enter();

        view.confirmDelete(wizard);

        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        assertThat(test(dialog).getHeader()).isEqualTo("Cannot delete sub-workflow: wizard");
        assertThat(find(Span.class, dialog).single().getText())
                .isEqualTo("This sub-workflow is referenced 1 time(s):\n\n"
                           + "• Workflow II entry | Command: rest||\n");

        test(dialog).confirm();

        assertThat(tables()).containsExactly(wizard);
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void confirmDelete_ofAnUncalledTable_removesItAfterConfirming() {
        SubWorkflowData wizard = table("wizard");
        wizard.getCommands().add(calling("again||", wizard));
        SubWorkflowData cellar = table("cellar");
        enter();

        view.confirmDelete(wizard);
        ConfirmDialog dialog = find(ConfirmDialog.class).single();

        assertThat(test(dialog).getHeader()).isEqualTo("Delete Sub-workflow");
        assertThat(test(dialog).getText()).contains("sub-workflow 'wizard'");
        assertThat(tables()).containsExactly(wizard, cellar);

        test(dialog).confirm();

        assertThat(tables()).containsExactly(cellar);
        assertThat(test(grid()).size()).isEqualTo(1);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void createDialog_staysOpenWithAReasonUntilTheNameIsAccepted() {
        table("cellar");
        enter();
        test(find(Button.class, view).withText("Create").single()).click();
        Dialog dialog = find(Dialog.class).single();
        TextField name = find(TextField.class, dialog).single();
        Button confirm = find(Button.class, dialog).withText("Create").single();

        test(confirm).click();
        assertThat(name.isInvalid()).isTrue();
        assertThat(name.getErrorMessage()).isEqualTo("A name is required.");

        test(name).setValue("Cellar");
        test(confirm).click();
        assertThat(name.getErrorMessage()).isEqualTo("A sub-workflow with this name already exists.");
        assertThat(dialog.isOpened()).isTrue();

        test(name).setValue("Wizard");
        test(confirm).click();
        assertThat(dialog.isOpened()).isFalse();
        assertThat(tables()).extracting(SubWorkflowData::getName).containsExactly("cellar", "Wizard");
    }

    @Test
    void renameDialog_startsWithTheCurrentNameAndRenames() {
        SubWorkflowData wizard = table("wizard");
        enter();
        Dialog dialog = view.buildRenameDialog(wizard);
        UI.getCurrent().add(dialog);
        dialog.open();
        TextField name = find(TextField.class, dialog).single();

        assertThat(name.getValue()).isEqualTo("wizard");

        test(name).setValue("Sorcerer");
        test(find(Button.class, dialog).withText("Rename").single()).click();

        assertThat(wizard.getName()).isEqualTo("Sorcerer");
        assertThat(dialog.isOpened()).isFalse();
    }
}
