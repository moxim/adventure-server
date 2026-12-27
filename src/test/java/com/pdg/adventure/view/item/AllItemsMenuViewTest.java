package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.RouteIds;

/** The list of every item of an adventure, wherever it starts, and creating one in any of those places. */
class AllItemsMenuViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private VocabularyData vocabulary;
    private AdventureData adventure;
    private LocationData hall;
    private ItemContainerData bag;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        vocabulary = new VocabularyData();
        bag = new ItemContainerData("bag");
        TestSupporter.createItem("bag", "bag", vocabulary).copyAttributesTo(bag);
        bag.getItems().add(TestSupporter.createItem("coin", "coin", vocabulary));
        hall = TestSupporter.createLocation("hall", bag);
        adventure = TestSupporter.createAdventure("adv-1", vocabulary, hall, TestSupporter.createLocation("cave"));
        adventure.getPlayerPocket().getItems().add(TestSupporter.createItem("lamp", "lamp", vocabulary));
        TestSupporter.addUnplaced(adventure, TestSupporter.createItem("ghost", "ghost", vocabulary));

        UserData testUser = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private AllItemsMenuView openView() {
        AllItemsMenuView view = new AllItemsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(adventureRoute());
        view.beforeEnter(event);
        return view;
    }

    private static RouteParameters adventureRoute() {
        return new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"));
    }

    @SuppressWarnings("unchecked")
    private Grid<ItemRow> grid(AllItemsMenuView aView) {
        return find(Grid.class, aView).single();
    }

    private List<ItemRow> rows(AllItemsMenuView aView) {
        var tester = test(grid(aView));
        return IntStream.range(0, tester.size()).mapToObj(tester::getRow).toList();
    }

    private ItemRow row(AllItemsMenuView aView, String anItemId) {
        return rows(aView).stream().filter(row -> anItemId.equals(row.getId())).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private ComboBox<ItemPlacement.Place> createIn(AllItemsMenuView aView) {
        return find(ComboBox.class, aView).withCaption("Create in").single();
    }

    private Button createButton(AllItemsMenuView aView) {
        return find(Button.class, aView).withText("Create Item").single();
    }

    private void choose(AllItemsMenuView aView, String aLabel) {
        ComboBox<ItemPlacement.Place> places = createIn(aView);
        places.setValue(places.getListDataView().getItems().filter(place -> aLabel.equals(place.label()))
                              .findFirst().orElseThrow());
    }

    private String chosen(AllItemsMenuView aView) {
        return createIn(aView).getValue().label();
    }

    /** Presses Create Item with a stand-in UI and returns the query the editor was opened with. */
    private QueryParameters queryOfCreate(AllItemsMenuView aView) {
        Button create = createButton(aView);
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            create.click();
        } finally {
            UI.setCurrent(ui);
        }
        ArgumentCaptor<QueryParameters> query = ArgumentCaptor.forClass(QueryParameters.class);
        verify(navigator).navigate(eq(ItemEditorView.class), eq(adventureRoute()), query.capture());
        return query.getValue();
    }

    @Test
    void listsItemsWhereverTheyStart() {
        AllItemsMenuView view = openView();

        assertThat(rows(view)).extracting(ItemRow::getId, ItemRow::getStartsIn).containsExactlyInAnyOrder(
                tuple("bag", "hall"), tuple("coin", "Contents of a bag (hall)"), tuple("lamp", "your pocket"),
                tuple("ghost", "Not placed"));
        assertThat(grid(view).getColumns()).extracting(Grid.Column::getHeaderText).contains("Starts in")
                                           .doesNotContain("Location");
        assertThat(find(Span.class, view).withText("Total Items: 4").all()).hasSize(1);
    }

    @Test
    void referencesThatLeadNowhere_areLeftOut() {
        hall.getItemContainerData().getItems().add(null);
        adventure.getUnplacedItems().getItems().add(null);

        assertThat(rows(openView())).hasSize(4);
    }

    @Test
    void anAdventureWithoutItems_hasAnEmptyList() {
        hall.getItemContainerData().getItems().clear();
        adventure.getPlayerPocket().getItems().clear();
        adventure.getUnplacedItems().getItems().clear();

        AllItemsMenuView view = openView();

        assertThat(rows(view)).isEmpty();
        assertThat(createButton(view).isEnabled()).isTrue();
    }

    @Test
    void createIn_startsWithNotPlaced_andCreateIsEnabled() {
        AllItemsMenuView view = openView();

        assertThat(chosen(view)).isEqualTo("Not placed");
        assertThat(createButton(view).isEnabled()).isTrue();
    }

    @Test
    void createIn_offersEveryPlace() {
        assertThat(test(createIn(openView())).getSuggestions())
                .containsExactly("Not placed", "your pocket", "cave", "hall", "Contents of a bag (hall)");
    }

    @Test
    void createIn_cannotBeCleared() {
        AllItemsMenuView view = openView();
        choose(view, "cave");

        createIn(view).setValue(null);

        assertThat(chosen(view)).isEqualTo("Not placed");
    }

    @Test
    void create_passesTheChosenPlace() {
        AllItemsMenuView view = openView();

        assertThat(queryOfCreate(view)).isEqualTo(QueryParameters.of("from", "all-items"));

        choose(view, "your pocket");
        assertThat(queryOfCreate(view)).isEqualTo(ItemEditorView.newItemIn(adventure.getPlayerPocket(), true));

        choose(view, "Contents of a bag (hall)");
        assertThat(queryOfCreate(view)).isEqualTo(ItemEditorView.newItemIn(bag, true));
    }

    @Test
    void search_findsTheStartingPlace() {
        AllItemsMenuView view = openView();

        test(find(TextField.class, view).single()).setValue("not placed");

        assertThat(rows(view)).extracting(ItemRow::getId).containsExactly("ghost");
    }

    @Test
    void deletingAnUnplacedItem_removesItFromTheList() {
        AllItemsMenuView view = openView();

        view.confirmDeleteItem(row(view, "ghost"));
        test(find(ConfirmDialog.class).single()).confirm();

        assertThat(adventure.getUnplacedItems().getItems()).isEmpty();
        assertThat(rows(view)).extracting(ItemRow::getId).containsExactlyInAnyOrder("bag", "coin", "lamp");
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void deletingAPocketItem_works() {
        AllItemsMenuView view = openView();

        view.confirmDeleteItem(row(view, "lamp"));
        test(find(ConfirmDialog.class).single()).confirm();

        assertThat(adventure.getPlayerPocket().getItems()).isEmpty();
        assertThat(rows(view)).extracting(ItemRow::getId).containsExactlyInAnyOrder("bag", "coin", "ghost");
    }

    @Test
    void afterADelete_theChosenPlaceStays_unlessItIsGone() {
        AllItemsMenuView view = openView();
        choose(view, "Contents of a bag (hall)");

        view.confirmDeleteItem(row(view, "coin"));
        test(find(ConfirmDialog.class).single()).confirm();
        assertThat(chosen(view)).isEqualTo("Contents of a bag (hall)");

        view.confirmDeleteItem(row(view, "bag"));
        test(find(ConfirmDialog.class).single()).confirm();
        assertThat(chosen(view)).isEqualTo("Not placed");
        assertThat(test(createIn(view)).getSuggestions()).doesNotContain("Contents of a bag (hall)");
    }

    private void move(AllItemsMenuView aView, String anItemId, String aDestination) {
        aView.openMoveDialog(row(aView, anItemId));
        MoveItemDialog dialog = find(MoveItemDialog.class).single();
        test(find(ComboBox.class, dialog).single()).selectItem(aDestination);
        test(find(Button.class, dialog).withText("Move").single()).click();
    }

    @Test
    void movingAnItem_keepsItsRow_andChangesWhereItStarts() {
        AllItemsMenuView view = openView();

        move(view, "ghost", "your pocket");

        assertThat(rows(view)).hasSize(4);
        assertThat(row(view, "ghost").getStartsIn()).isEqualTo("your pocket");
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void movingTheHolderThatIsChosenInCreateIn_keepsItChosen() {
        AllItemsMenuView view = openView();
        choose(view, "Contents of a bag (hall)");

        move(view, "bag", "cave");

        assertThat(chosen(view)).isEqualTo("Contents of a bag (cave)");
        assertThat(row(view, "coin").getStartsIn()).isEqualTo("Contents of a bag (cave)");
    }

    @Test
    void anItemNamedByACreateAction_cannotBeDeleted() {
        CreateActionData create = new CreateActionData();
        create.setThingId("ghost");
        create.setContainerId("hall");
        CommandData command = TestSupporter.createCommand("summon", vocabulary);
        command.getActions().add(create);
        hall.setCommandProviderData(TestSupporter.createCommandProvider("chain", command));
        AllItemsMenuView view = openView();

        view.confirmDeleteItem(row(view, "ghost"));

        assertThat(find(ConfirmDialog.class).all()).isEmpty();
        assertThat(test(find(Notification.class).single()).getText()).contains("referenced in 1 command(s)");
        assertThat(adventure.getUnplacedItems().getItems()).extracting(ItemData::getId).containsExactly("ghost");
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void theItemUsage_namesTheItemByItsShortDescription() {
        bag.getDescriptionData().setShortDescription("a leather bag");
        AllItemsMenuView view = openView();

        view.list().showUsages(row(view, "bag"));

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getHeader()).isEqualTo("Item Usage: a leather bag");
    }
}
