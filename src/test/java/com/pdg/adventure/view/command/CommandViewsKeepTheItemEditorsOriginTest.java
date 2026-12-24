package com.pdg.adventure.view.command;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.item.ItemEditorView;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/**
 * "Manage Commands" leads away from the item editor and back. The command views hand the editor's query
 * parameters on, so the editor still knows which item list the author came from when they return, even when
 * the way back is a new navigation rather than a step back in the browser history.
 */
class CommandViewsKeepTheItemEditorsOriginTest extends BrowserlessTest {

    private static final QueryParameters ORIGIN = QueryParameters.of("from", "all-items");

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        VocabularyData vocabulary = new VocabularyData();
        ItemData item = TestSupporter.createItem("item-1", "sword", vocabulary);
        item.setCommandProviderData(
                TestSupporter.createCommandProvider("chain-1", TestSupporter.createCommand("take", vocabulary)));
        adventure = TestSupporter.createAdventure("adventure-1", vocabulary,
                TestSupporter.createLocation("location-1", item));

        UserData testUser = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        when(accessService.findEditableAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static RouteParameters itemRoute() {
        return RouteIds.item("adventure-1", "item-1");
    }

    private static BeforeEnterEvent itemScopedEntry() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(itemRoute());
        when(event.getLocation()).thenReturn(new Location("author/adventures/adventure-1", ORIGIN));
        return event;
    }

    private CommandsMenuView openCommandsMenu() {
        CommandsMenuView view = new CommandsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(itemScopedEntry());
        return view;
    }

    /** Runs the action with a stand-in UI and verifies it opened the command editor with the origin. */
    private static void assertOpensTheCommandEditorWithTheOrigin(Runnable anAction) {
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            anAction.run();
        } finally {
            UI.setCurrent(ui);
        }
        verify(navigator).navigate(eq(CommandEditorView.class), any(RouteParameters.class), eq(ORIGIN));
    }

    @Test
    void commandsMenu_back_returnsToTheItemEditorWithItsOrigin() {
        CommandsMenuView view = openCommandsMenu();
        Button back = find(Button.class, view).withText("Back").single();

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            back.click();

            navigation.verify(() -> HistoryNavigation.navigateUp(ItemEditorView.class, itemRoute(), ORIGIN, false));
        }
    }

    @Test
    void commandsMenu_create_takesTheOriginAlong() {
        CommandsMenuView view = openCommandsMenu();
        Button create = find(Button.class, view).withText("Create").single();

        assertOpensTheCommandEditorWithTheOrigin(create::click);
    }

    @Test
    void commandsMenu_editingACommand_takesTheOriginAlong() {
        CommandsMenuView view = openCommandsMenu();
        @SuppressWarnings("unchecked")
        Grid<CommandData> grid = find(Grid.class, view).single();
        var tester = test(grid);

        assertOpensTheCommandEditorWithTheOrigin(() -> tester.doubleClickRow(0));
    }

    @Test
    void commandEditor_back_returnsToTheCommandsMenuWithTheOrigin() {
        CommandEditorView view = new CommandEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(itemScopedEntry());
        Button back = find(Button.class, view).withText("Back").single();

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            back.click();

            // a new item command already counts as changed (noun filled in): not what this test is about
            navigation.verify(() -> HistoryNavigation.navigateUp(eq(CommandsMenuView.class), eq(itemRoute()),
                                                                 eq(ORIGIN), anyBoolean()));
        }
    }

    @Test
    void theCommandsOfAnUnplacedItem_openAndLeadBackToIt() {
        ItemData item = adventure.getLocationData().get("location-1").getItemContainerData().getItems().removeFirst();
        TestSupporter.addUnplaced(adventure, item);
        CommandsMenuView list = openCommandsMenu();
        assertThat(test(find(Grid.class, list).single()).size()).isEqualTo(1);
        CommandEditorView editor = new CommandEditorView(adventureService, accessService);
        UI.getCurrent().add(editor);
        editor.beforeEnter(itemScopedEntry());

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            find(Button.class, editor).withText("Back").single().click();
            find(Button.class, list).withText("Back").single().click();

            navigation.verify(() -> HistoryNavigation.navigateUp(eq(CommandsMenuView.class), eq(itemRoute()),
                                                                 eq(ORIGIN), anyBoolean()));
            navigation.verify(() -> HistoryNavigation.navigateUp(ItemEditorView.class, itemRoute(), ORIGIN, false));
        }
    }
}
