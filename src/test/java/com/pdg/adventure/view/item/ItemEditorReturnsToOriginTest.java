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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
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
    private AdventureAccessService accessService;
    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        VocabularyData vocabulary = new VocabularyData();
        adventureData = TestSupporter.createAdventure("adventure-1", vocabulary,
                TestSupporter.createLocation("location-1", TestSupporter.createItem("item-1", "sword", vocabulary)),
                TestSupporter.createLocation("location-2", TestSupporter.createItem("item-2", "torch", vocabulary),
                                             holder("cat", "coin", vocabulary)));
        adventureData.getPlayerPocket().getItems().add(TestSupporter.createItem("watch", "watch", vocabulary));
        TestSupporter.addUnplaced(adventureData, TestSupporter.createItem("ghost", "ghost", vocabulary));
        TestSupporter.addUnplaced(adventureData, holder("bag", "feather", vocabulary));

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

    private static ItemContainerData holder(String aNoun, String aHeldNoun, VocabularyData aVocabulary) {
        ItemContainerData holder = new ItemContainerData(aNoun);
        TestSupporter.createItem(aNoun, aNoun, aVocabulary).copyAttributesTo(holder);
        holder.getItems().add(TestSupporter.createItem(aHeldNoun, aHeldNoun, aVocabulary));
        return holder;
    }

    private static RouteParameters adventureRoute() {
        return new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"));
    }

    private static RouteParameters locationRoute() {
        return new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), "location-1"),
                                   new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"));
    }

    private ItemEditorView openEditor(String anItemId, QueryParameters aQuery) {
        ItemEditorView view = new ItemEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(
                anItemId == null ? adventureRoute() : RouteIds.item("adventure-1", anItemId));
        when(event.getLocation()).thenReturn(new Location(ALL_ITEMS_PATH + "/new", aQuery));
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

    @ParameterizedTest
    @CsvSource({"item-1, locations/location-1/items", "coin, items/cat/contents", "watch, items", "ghost, items",
                "feather, items/bag/contents"})
    void back_withoutAnOrigin_goesToTheListTheItemIsIn(String anItemId, String anExpectedPath) {
        ItemEditorView view = openEditor(anItemId, QueryParameters.empty());

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly("author/adventures/adventure-1/" + anExpectedPath);
    }

    @Test
    void back_fromANewItem_goesToTheListItWouldBeIn() {
        ItemEditorView unplaced = openEditor(null, QueryParameters.empty());
        test(button(unplaced, "Back")).click();
        assertThat(requestedStepBackPaths()).containsExactly(ALL_ITEMS_PATH);

        ItemEditorView inLocation = openEditor(null, ItemEditorView.newItemIn(
                adventureData.getLocationData().get("location-1").getItemContainerData(), false));
        test(button(inLocation, "Back")).click();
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

            navigation.verify(() -> HistoryNavigation.navigateUp(AllItemsMenuView.class, adventureRoute(), QueryParameters.empty(), true));
        }
    }

    @Test
    void back_withUnsavedChanges_afterOpeningFromALocationsItems_navigatesToThatList() {
        ItemEditorView view = openEditor("item-1", QueryParameters.empty());
        test(find(IntegerField.class, view).withCaption("Weight").single()).setValue(7);

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            test(button(view, "Back")).click();

            navigation.verify(() -> HistoryNavigation.navigateUp(ItemsMenuView.class, locationRoute(), QueryParameters.empty(), true));
        }
    }

    @Test
    void save_afterOpeningFromAllItems_returnsToAllItems() {
        ItemEditorView view = openEditor("item-1", FROM_ALL_ITEMS);
        test(find(IntegerField.class, view).withCaption("Weight").single()).setValue(7);

        test(button(view, "Save")).click();

        verify(adventureService).saveAdventureData(any());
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
        AllItemsMenuView view = new AllItemsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(adventureRoute());
        view.beforeEnter(event);
        return view;
    }

    /** Runs the action with a stand-in UI and returns the route parameters it opened the item editor with. */
    private static RouteParameters editorOpenedWithOriginBy(Runnable anAction) {
        return editorOpenedBy(anAction, FROM_ALL_ITEMS);
    }

    private static RouteParameters editorOpenedBy(Runnable anAction, QueryParameters anExpectedQuery) {
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            anAction.run();
        } finally {
            UI.setCurrent(ui);
        }
        ArgumentCaptor<RouteParameters> route = ArgumentCaptor.forClass(RouteParameters.class);
        verify(navigator).navigate(eq(ItemEditorView.class), route.capture(), eq(anExpectedQuery));
        return route.getValue();
    }

    @Test
    void allItems_createItem_opensTheEditorWithItsOrigin() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        ComboBox<ItemPlacement.Place> places = find(ComboBox.class, view).single();
        places.setValue(places.getListDataView().getItems().filter(place -> "location-2".equals(place.label()))
                              .findFirst().orElseThrow());
        Button create = button(view, "Create Item");

        ItemContainerData chosen = adventureData.getLocationData().get("location-2").getItemContainerData();
        RouteParameters route = editorOpenedBy(create::click, ItemEditorView.newItemIn(chosen, true));

        assertThat(route).isEqualTo(adventureRoute());
    }

    @Test
    void allItems_doubleClick_opensTheEditorWithItsOrigin() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        Grid<ItemRow> grid = find(Grid.class, view).single();
        var tester = test(grid);

        int row = IntStream.range(0, tester.size())
                           .filter(i -> "item-2".equals(tester.getRow(i).getId())).findFirst().orElseThrow();

        RouteParameters route = editorOpenedWithOriginBy(() -> tester.doubleClickRow(row));

        assertThat(route).isEqualTo(RouteIds.item("adventure-1", "item-2"));
    }

    @Test
    void allItems_afterADelete_stillListsTheOthersAndOpensThem() {
        AllItemsMenuView view = openAllItems();
        @SuppressWarnings("unchecked")
        Grid<ItemRow> grid = find(Grid.class, view).single();
        int before = test(grid).size();
        view.confirmDeleteItem(test(grid).getRow(0));

        test(find(ConfirmDialog.class).single()).confirm();

        @SuppressWarnings("unchecked")
        Grid<ItemRow> refreshed = find(Grid.class, view).single();
        assertThat(test(refreshed).size()).isEqualTo(before - 1);
        var tester = test(refreshed);
        RouteParameters route = editorOpenedWithOriginBy(() -> tester.doubleClickRow(0));
        assertThat(route).isEqualTo(RouteIds.item("adventure-1", "item-2"));
    }
}
