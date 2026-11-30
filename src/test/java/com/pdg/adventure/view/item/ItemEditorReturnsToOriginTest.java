package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.command.CommandsMenuView;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Leaving the item editor takes the author back to the list they opened it from: the adventure-wide
 * {@link AllItemsMenuView} or one location's {@link ItemsMenuView}. The origin travels in the editor's URL.
 */
class ItemEditorReturnsToOriginTest extends BrowserlessTest {

    private static final String ALL_ITEMS_PATH = "author/adventures/adventure-1/items";
    private static final String LOCATION_ITEMS_PATH = "author/adventures/adventure-1/locations/location-1/items";
    private static final QueryParameters FROM_ALL_ITEMS = QueryParameters.of("from", "all-items");

    private AdventureService adventureService;
    private ItemService itemService;
    private AdventureAccessService accessService;
    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        itemService = mock(ItemService.class);
        accessService = mock(AdventureAccessService.class);

        VocabularyData vocabulary = new VocabularyData();
        adventureData = TestSupporter.createAdventure("adventure-1", vocabulary,
                TestSupporter.createLocation("location-1", TestSupporter.createItem("item-1", "sword", vocabulary)),
                TestSupporter.createLocation("location-2", TestSupporter.createItem("item-2", "torch", vocabulary)));

        UserData testUser = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        when(accessService.findAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static RouteParameters adventureRoute() {
        return new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"));
    }

    private static RouteParameters locationRoute() {
        return new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), "location-1"),
                                   new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"));
    }

    private ItemEditorView openEditor(String anItemId, QueryParameters aQuery) {
        ItemEditorView view = new ItemEditorView(adventureService, itemService, accessService);
        UI.getCurrent().add(view);
        List<RouteParam> params = new ArrayList<>(List.of(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "location-1")));
        if (anItemId != null) {
            params.add(new RouteParam(RouteIds.ITEM_ID.getValue(), anItemId));
        }
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params.toArray(RouteParam[]::new)));
        when(event.getLocation()).thenReturn(new Location(LOCATION_ITEMS_PATH + "/new", aQuery));
        view.beforeEnter(event);
        return view;
    }

    private Button button(Object aView, String aText) {
        return find(Button.class, (com.vaadin.flow.component.Component) aView).withText(aText).single();
    }

    private static List<Object> requestedStepBackPaths() {
        return UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations().stream()
                 .map(PendingJavaScriptInvocation::getInvocation)
                 .filter(invocation -> invocation.getExpression().contains("stepBackTo"))
                 .map(invocation -> (Object) invocation.getParameters().getFirst())
                 .toList();
    }

    @Test
    void back_afterOpeningFromAllItems_returnsToAllItems() {
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly(ALL_ITEMS_PATH);
    }

    @Test
    void back_afterOpeningFromALocationsItems_returnsToThatList() {
        ItemEditorView view = openEditor("item-1", QueryParameters.empty());

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly(LOCATION_ITEMS_PATH);
    }

    @Test
    void back_withAnUnknownOrigin_returnsToTheLocationsItems() {
        ItemEditorView view = openEditor("item-1", QueryParameters.of("from", "somewhere"));

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly(LOCATION_ITEMS_PATH);
    }

    @Test
    void cancel_afterOpeningFromAllItems_returnsToAllItems() {
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);

        test(button(view, "Cancel")).click();

        assertThat(requestedStepBackPaths()).containsExactly(ALL_ITEMS_PATH);
    }

    @Test
    void back_withUnsavedChanges_afterOpeningFromAllItems_navigatesToAllItems() {
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);
        test(find(IntegerField.class, view).withCaption("Weight").single()).setValue(7);

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            test(button(view, "Back")).click();

            navigation.verify(() -> HistoryNavigation.navigateUp(AllItemsMenuView.class, adventureRoute(), true));
        }
    }

    @Test
    void back_withUnsavedChanges_afterOpeningFromALocationsItems_navigatesToThatList() {
        ItemEditorView view = openEditor("item-1", QueryParameters.empty());
        test(find(IntegerField.class, view).withCaption("Weight").single()).setValue(7);

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            test(button(view, "Back")).click();

            navigation.verify(() -> HistoryNavigation.navigateUp(ItemsMenuView.class, locationRoute(), true));
        }
    }

    @Test
    void save_afterOpeningFromAllItems_returnsToAllItems() {
        when(itemService.saveItem(any(ItemData.class))).thenAnswer(call -> call.getArgument(0));
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);
        test(find(IntegerField.class, view).withCaption("Weight").single()).setValue(7);

        test(button(view, "Save")).click();

        verify(itemService).saveItem(any(ItemData.class));
        assertThat(requestedStepBackPaths()).containsExactly(ALL_ITEMS_PATH);
    }

    @Test
    void manageCommands_takesTheOriginAlong() {
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);
        Button commands = button(view, "Manage Commands");
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);

        UI.setCurrent(navigator);
        try {
            commands.click();
        } finally {
            UI.setCurrent(ui);
        }

        verify(navigator).navigate(eq(CommandsMenuView.class), any(RouteParameters.class), eq(FROM_ALL_ITEMS));
    }

    private AllItemsMenuView openAllItems() {
        AllItemsMenuView view = new AllItemsMenuView(adventureService, itemService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(adventureRoute());
        view.beforeEnter(event);
        return view;
    }

    /** Runs the action with a stand-in UI and returns the route parameters it opened the item editor with. */
    private static RouteParameters editorOpenedWithOriginBy(Runnable anAction) {
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            anAction.run();
        } finally {
            UI.setCurrent(ui);
        }
        ArgumentCaptor<RouteParameters> route = ArgumentCaptor.forClass(RouteParameters.class);
        verify(navigator).navigate(eq(ItemEditorView.class), route.capture(), eq(FROM_ALL_ITEMS));
        return route.getValue();
    }

    @Test
    void allItems_createItem_opensTheEditorWithItsOrigin() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        ComboBox<LocationData> locations = find(ComboBox.class, view).single();
        locations.setValue(adventureData.getLocationData().get("location-2"));
        Button create = button(view, "Create Item");

        RouteParameters route = editorOpenedWithOriginBy(create::click);

        assertThat(route.get(RouteIds.LOCATION_ID.getValue())).contains("location-2");
        assertThat(route.get(RouteIds.ITEM_ID.getValue())).isEmpty();
    }

    @Test
    void allItems_doubleClick_opensTheEditorWithItsOrigin() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        Grid<ItemLocationPairAdapter> grid = find(Grid.class, view).single();
        var tester = test(grid);

        RouteParameters route = editorOpenedWithOriginBy(() -> tester.doubleClickRow(1));

        assertThat(route.get(RouteIds.ITEM_ID.getValue())).contains("item-2");
        assertThat(route.get(RouteIds.LOCATION_ID.getValue())).contains("location-2");
    }

    @Test
    void allItems_afterADelete_stillListsAllItemsAndOpensThemWithTheirOwnLocation() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        Grid<ItemLocationPairAdapter> grid = find(Grid.class, view).single();
        view.confirmDeleteItem(test(grid).getRow(0));

        test(find(ConfirmDialog.class).single()).confirm();

        @SuppressWarnings("unchecked")
        Grid<ItemLocationPairAdapter> refreshed = find(Grid.class, view).single();
        assertThat(test(refreshed).size()).isEqualTo(1);
        var tester = test(refreshed);
        RouteParameters route = editorOpenedWithOriginBy(() -> tester.doubleClickRow(0));
        assertThat(route.get(RouteIds.ITEM_ID.getValue())).contains("item-2");
        assertThat(route.get(RouteIds.LOCATION_ID.getValue())).contains("location-2");
    }
}
