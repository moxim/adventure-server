package com.pdg.adventure.view.workflow;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

class SubWorkflowEditorViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private SubWorkflowEditorView view;
    private AdventureData adventure;
    private SubWorkflowData wizard;
    private CommandData b;
    private CommandData a;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        AdventureAccessService accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setTitle("The Demo");
        adventure.setLocationData(new HashMap<>());
        b = new CommandData(new CommandDescriptionData("b||"));
        a = new CommandData(new CommandDescriptionData("a||"));
        wizard = new SubWorkflowData();
        wizard.setName("wizard");
        wizard.getCommands().addAll(List.of(b, a));
        adventure.getWorkflowData().getSubWorkflows().add(wizard);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view = new SubWorkflowEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private BeforeEnterEvent enter(String aSubWorkflowId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.SUB_WORKFLOW_ID.getValue(), aSubWorkflowId)));
        view.beforeEnter(event);
        return event;
    }

    @SuppressWarnings("unchecked")
    private Grid<CommandData> grid() {
        return (Grid<CommandData>) (Grid<?>) find(Grid.class, view).single();
    }

    private List<CommandData> shownEntries() {
        var gridTester = test(grid());
        return IntStream.range(0, gridTester.size()).mapToObj(gridTester::getRow).toList();
    }

    private Button button(String aText) {
        return find(Button.class, view).withText(aText).single();
    }

    @Test
    void theScreen_namesTheTableAndExplainsHowItRuns() {
        enter(wizard.getId());

        assertThat(view.getPageTitle()).isEqualTo("Sub-workflow wizard for The Demo");
        assertThat(find(Span.class, view).all()).extracting(Span::getText).contains(
                "Entries run from top to bottom until an Exit. Called from a typed command, only entries whose " +
                "words match run; called from Workflow I or II, all do.");
        assertThat(grid().getEmptyStateText()).isEqualTo("No entries yet. Create one to get started.");
        assertThat(button("Create")).isNotNull();
        assertThat(button("Back")).isNotNull();
    }

    @Test
    void theList_showsTheEntriesInTheAuthorsOrderAndCannotBeSorted() {
        enter(wizard.getId());

        assertThat(shownEntries()).containsExactly(b, a);
        assertThat(grid().getColumns()).noneMatch(Grid.Column::isSortable);
    }

    @Test
    void move_swapsTheEntryWithItsNeighbourSavesAndKeepsItSelected() {
        enter(wizard.getId());

        view.move(a, -1);

        assertThat(wizard.getCommands()).containsExactly(a, b);
        assertThat(shownEntries()).containsExactly(a, b);
        assertThat(grid().getSelectedItems()).containsExactly(a);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void move_beyondEitherEnd_changesAndSavesNothing() {
        enter(wizard.getId());

        view.move(b, -1);
        view.move(a, 1);

        assertThat(wizard.getCommands()).containsExactly(b, a);
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void moveButtons_areDisabledWithoutASelectedRow() {
        enter(wizard.getId());

        assertMoveButtons(false, false);

        grid().select(b);
        grid().deselectAll();
        assertMoveButtons(false, false);
    }

    @Test
    void moveButtons_areDisabledAtTheEndTheyPointBeyond() {
        CommandData c = new CommandData(new CommandDescriptionData("c||"));
        wizard.getCommands().add(c);
        enter(wizard.getId());

        grid().select(b);
        assertMoveButtons(false, true);

        grid().select(a);
        assertMoveButtons(true, true);

        grid().select(c);
        assertMoveButtons(true, false);
    }

    @Test
    void moveButtons_followTheSelectedEntryAfterAMove() {
        enter(wizard.getId());
        grid().select(b);

        test(button("Move down")).click();
        assertMoveButtons(true, false);

        test(button("Move up")).click();
        assertMoveButtons(false, true);
    }

    private void assertMoveButtons(boolean anUpEnabled, boolean aDownEnabled) {
        assertThat(button("Move up").isEnabled()).as("Move up").isEqualTo(anUpEnabled);
        assertThat(button("Move down").isEnabled()).as("Move down").isEqualTo(aDownEnabled);
    }

    @Test
    void moveButtons_moveTheSelectedEntry() {
        enter(wizard.getId());
        grid().select(b);

        test(button("Move down")).click();
        assertThat(wizard.getCommands()).containsExactly(a, b);

        test(button("Move up")).click();
        assertThat(wizard.getCommands()).containsExactly(b, a);
    }

    @Test
    void confirmingDelete_removesTheEntryFromTheTableAndDisablesTheMoveButtons() {
        enter(wizard.getId());
        grid().select(b);

        ConfirmDialog dialog = view.buildDeleteConfirmDialog(b);
        UI.getCurrent().add(dialog);
        dialog.open();
        assertThat(test(dialog).getHeader()).isEqualTo("Delete Sub-workflow entry");
        assertThat(test(dialog).getText()).contains("sub-workflow entry 'b'");
        test(dialog).confirm();

        assertThat(wizard.getCommands()).containsExactly(a);
        assertThat(shownEntries()).containsExactly(a);
        assertThat(button("Move up").isEnabled()).isFalse();
        assertThat(button("Move down").isEnabled()).isFalse();
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void theDeletePrompt_namesAnEntryWithoutWordsByItsActions() {
        CommandData wordless = new CommandData();
        MessageActionData message = new MessageActionData();
        message.setMessageId("greeting");
        wordless.addAction(message);
        wordless.addAction(new ExitActionData());
        wizard.getCommands().add(wordless);
        enter(wizard.getId());

        assertThat(deletePrompt(wordless))
                .contains("sub-workflow entry '(no words): MESSAGE greeting, EXIT'");
    }

    @Test
    void theDeletePrompt_namesAnEntryWithoutWordsOrActions() {
        CommandData empty = new CommandData();
        wizard.getCommands().add(empty);
        enter(wizard.getId());

        assertThat(deletePrompt(empty)).contains("sub-workflow entry '(no words)'");
    }

    private String deletePrompt(CommandData anEntry) {
        ConfirmDialog dialog = view.buildDeleteConfirmDialog(anEntry);
        UI.getCurrent().add(dialog);
        dialog.open();
        return test(dialog).getText();
    }

    @Test
    void afterTheSessionIsRestored_theScreenStillKnowsItsTable() {
        enter(wizard.getId());
        view.removeFromParent();

        SubWorkflowEditorView restored = SerializationUtils.roundtrip(view);

        assertThat(restored.commands()).containsExactly(b, a);
        assertThat(restored.routeParameters(null)).isEqualTo(
                SubWorkflowEditorView.tableParameters("adv-1", wizard.getId(), null));
    }

    @Test
    void anUnknownTableId_forwardsToTheSubWorkflows() {
        BeforeEnterEvent event = enter("gone");

        verify(event).forwardTo(SubWorkflowsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
    }
}
