package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.AdventureContents;

/** Authoring an item that holds things, and what it holds: a cat in the hall, with a coin. */
class ItemContentsMenuViewTest extends BrowserlessTest {

    private static final String ITEMS_PATH = "author/adventures/adventure-1/items";

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private VocabularyData vocabulary;
    private AdventureData adventure;
    private LocationData hall;
    private ItemData lamp;
    private ItemContainerData cat;
    private ItemData coin;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        vocabulary = new VocabularyData();
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        cat = holder("cat");
        coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setParentContainerId("cat");
        cat.getItems().add(coin);
        hall = TestSupporter.createLocation("location-1", lamp, cat);
        adventure = TestSupporter.createAdventure("adventure-1", vocabulary, hall);

        UserData user = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(accessService.findEditableAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void canHoldThings_turnsTheItemIntoAContainer() {
        lamp.setWeight(7);
        lamp.setContainable(true);
        lamp.setCommandProviderData(TestSupporter.createCommandProvider("chain",
                TestSupporter.createCommand("rub", vocabulary)));
        ItemEditorView view = openEditor("lamp");
        checkbox(view, "Can hold things").setValue(true);

        save(view);

        ItemData saved = hall.getItemContainerData().getItems().getFirst();
        assertThat(saved).isInstanceOfSatisfying(ItemContainerData.class, holder -> {
            assertThat(holder.getId()).isEqualTo("lamp");
            assertThat(holder.getMaxSize()).isEqualTo(10);
            assertThat(holder.getWeight()).isEqualTo(7);
            assertThat(holder.isContainable()).isTrue();
            assertThat(holder.getDescriptionData()).isSameAs(lamp.getDescriptionData());
            assertThat(holder.getCommandProviderData()).isSameAs(lamp.getCommandProviderData());
        });
        verify(adventureService).saveAdventureData(adventure);
        assertThat(TestSupporter.wordsOutsideVocabulary(adventure)).isEmpty();
    }

    @Test
    void untickingCanHoldThings_turnsItBackIntoAnItem() {
        cat.getItems().clear();
        ItemEditorView view = openEditor("cat");
        checkbox(view, "Can hold things").setValue(false);

        save(view);

        ItemData saved = hall.getItemContainerData().getItems().get(1);
        assertThat(saved.getClass()).isEqualTo(ItemData.class);
        assertThat(saved.getId()).isEqualTo("cat");
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void anItemThatStaysWhatItIs_isSavedAsItself() {
        ItemEditorView view = openEditor("cat");
        number(view, "Weight").setValue(4);

        save(view);

        assertThat(hall.getItemContainerData().getItems().get(1)).isSameAs(cat);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void maximumWeight_isSavedAndShownAgain() {
        ItemEditorView view = openEditor("cat");
        number(view, "Maximum weight").setValue(3);
        number(view, "Maximum number of things").setValue(2);
        save(view);
        assertThat(cat.getMaxWeight()).isEqualTo(3);
        assertThat(cat.getMaxSize()).isEqualTo(2);

        ItemEditorView again = openEditor("cat");
        assertThat(number(again, "Maximum weight").getValue()).isEqualTo(3);
        assertThat(number(again, "Maximum number of things").getValue()).isEqualTo(2);

        number(again, "Maximum weight").clear();
        save(again);
        assertThat(cat.getMaxWeight()).isNull();
    }

    @Test
    void theHoldingFields_followTheCheckbox() {
        ItemEditorView view = openEditor("lamp");
        assertThat(number(view, "Maximum number of things").isEnabled()).isFalse();
        assertThat(number(view, "Maximum weight").isEnabled()).isFalse();
        assertThat(button(view, "Contents").isEnabled()).isFalse();

        checkbox(view, "Can hold things").setValue(true);

        assertThat(number(view, "Maximum number of things").isEnabled()).isTrue();
        assertThat(number(view, "Maximum weight").isEnabled()).isTrue();
        assertThat(button(view, "Contents").isEnabled()).as("not saved as a holder yet").isFalse();
        assertThat(button(openEditor("cat"), "Contents").isEnabled()).isTrue();
    }

    @Test
    void savingAHeldItem_keepsItInItsHolder() {
        ItemEditorView view = openEditor("coin");
        number(view, "Weight").setValue(5);

        save(view);

        assertThat(cat.getItems()).containsExactly(coin);
        assertThat(hall.getItemContainerData().getItems()).containsExactly(lamp, cat);
        assertThat(coin.getParentContainerId()).isEqualTo("cat");
        assertThat(coin.getLocationId()).isEqualTo("location-1");
    }

    @Test
    void newItemFromContents_isPutIntoTheHolder() {
        Word coinWord = vocabulary.findWord("coin").orElseThrow();
        ItemEditorView view = openNewItemIn(cat);
        find(VocabularyPickerField.class, view).all().stream().filter(field -> "Noun".equals(field.getLabel()))
                                               .findFirst().orElseThrow().setValue(coinWord);

        save(view);

        assertThat(cat.getItems()).hasSize(2);
        assertThat(cat.getItems().get(1).getParentContainerId()).isEqualTo("cat");
        assertThat(hall.getItemContainerData().getItems()).containsExactly(lamp, cat);
        assertThat(requestedStepBackPaths()).containsExactly(ITEMS_PATH + "/cat/contents");
    }

    @Test
    void contentsView_listsWhatTheHolderHolds() {
        ItemContentsMenuView view = openContents("cat");

        @SuppressWarnings("unchecked")
        Grid<ItemData> grid = find(Grid.class, view).single();
        assertThat(test(grid).size()).isEqualTo(1);
        assertThat(test(grid).getRow(0)).isSameAs(coin);
    }

    @Test
    void createItem_opensANewItemInTheHolder() {
        ItemContentsMenuView view = openContents("cat");
        Button create = button(view, "Create Item");
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            create.click();
        } finally {
            UI.setCurrent(ui);
        }

        verify(navigator).navigate(ItemEditorView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1")),
                QueryParameters.of("in", "cat"));
    }

    @Test
    void theContentsOfAPlainItem_forwardToAllItems() {
        ItemContentsMenuView view = new ItemContentsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = event("lamp");

        view.beforeEnter(event);

        verify(event).forwardTo(AllItemsMenuView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1")));
    }

    @Test
    void theContentsOfAnUnplacedHolder_canBeOpened() {
        hall.getItemContainerData().getItems().remove(cat);
        TestSupporter.addUnplaced(adventure, cat);

        @SuppressWarnings("unchecked")
        Grid<ItemData> grid = find(Grid.class, openContents("cat")).single();

        assertThat(test(grid).getRow(0)).isSameAs(coin);
    }

    @Test
    void back_fromAHeldItemsEditor_goesToTheHoldersContents() {
        ItemEditorView view = openEditor("coin");

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly(ITEMS_PATH + "/cat/contents");
    }

    @Test
    void back_fromTheContents_goesToTheHoldersEditor() {
        ItemContentsMenuView view = openContents("cat");

        test(button(view, "Back")).click();

        assertThat(requestedStepBackPaths()).containsExactly(ITEMS_PATH + "/cat/edit");
    }

    @Test
    void deletingAHolderThatHoldsSomething_isRefused() {
        Div container = new Div();
        UI.getCurrent().add(container);
        ItemViewSupporter supporter = new ItemViewSupporter(adventureService, adventure,
                hall.getItemContainerData(), container, new Button());

        cat.getDescriptionData().setShortDescription("a sleepy black cat");

        supporter.confirmDeleteListedItem(cat);

        assertThat(notificationText()).isEqualTo("Cannot delete item 'a sleepy black cat' because it still holds 1 thing(s).");
        assertThat(hall.getItemContainerData().getItems()).contains(cat);
    }

    @Test
    void deletingAHeldItemFromTheContents_takesItFromTheHolder() {
        Div container = new Div();
        UI.getCurrent().add(container);
        ItemViewSupporter supporter = new ItemViewSupporter(adventureService, adventure, cat, container,
                new Button());

        supporter.confirmDeleteListedItem(coin);
        test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).confirm();

        assertThat(cat.getItems()).isEmpty();
    }

    @Test
    void theDeleteQuestion_namesTheItemByItsShortDescription() {
        coin.getDescriptionData().setShortDescription("a very old and rather dirty silver coin");

        supporterFor(cat).confirmDeleteListedItem(coin);

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getText())
                .isEqualTo("Are you sure you want to delete item 'a very old and rather dirty silver coin'?");
    }

    @Test
    void theDeleteQuestion_namesAnItemWithoutShortDescriptionByItsNoun() {
        coin.setId("01mat3jgzapcnntvt6fferg6xz");
        coin.getDescriptionData().setShortDescription("");
        coin.getDescriptionData().setAdjective(null);

        supporterFor(cat).confirmDeleteListedItem(coin);

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getText())
                .isEqualTo("Are you sure you want to delete item 'coin'?");
    }

    @Test
    void deletingAnItemThatACommandUses_isRefusedByItsShortDescription() {
        lamp.getDescriptionData().setShortDescription("a brass lamp");
        CommandData command = TestSupporter.createCommand("give", vocabulary);
        command.addAction(new MoveItemActionData("lamp", "cat"));
        adventure.getWorkflowData().getCommands().add(command);

        supporterFor(hall.getItemContainerData()).confirmDeleteListedItem(lamp);

        assertThat(notificationText()).startsWith("Cannot delete item 'a brass lamp' because it is referenced in 1 ");
    }

    @Test
    void theItemUsage_namesTheItemByItsShortDescription() {
        lamp.getDescriptionData().setShortDescription("a brass lamp");

        supporterFor(hall.getItemContainerData()).showItemUsage(lamp);

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getHeader()).isEqualTo("Item Usage: a brass lamp");
    }

    private ItemViewSupporter supporterFor(ItemContainerData aListedContainer) {
        Div container = new Div();
        UI.getCurrent().add(container);
        return new ItemViewSupporter(adventureService, adventure, aListedContainer, container, new Button());
    }

    @Test
    void movingAHeldItemOutOfTheContents_removesItsRow() {
        Div container = new Div();
        UI.getCurrent().add(container);
        ItemViewSupporter supporter = new ItemViewSupporter(adventureService, adventure, cat, container,
                new Button());
        supporter.fillGUI();

        supporter.openMoveDialog(coin);
        MoveItemDialog dialog = find(MoveItemDialog.class).single();
        test(find(com.vaadin.flow.component.combobox.ComboBox.class, dialog).single()).selectItem("location-1");
        test(find(Button.class, dialog).withText("Move").single()).click();

        assertThat(cat.getItems()).isEmpty();
        assertThat(hall.getItemContainerData().getItems()).containsExactly(lamp, cat, coin);
        Grid<?> grid = find(Grid.class, container).single();
        assertThat(test(grid).size()).isZero();
    }

    @Test
    void theListOfAllItems_includesHeldThings() {
        assertThat(AdventureContents.collectAllItems(adventure)).extracting(ItemData::getId)
                .containsExactly("lamp", "cat", "coin");
    }

    @Test
    void untickingCanHoldThings_isRefusedWhileItHolds() {
        ItemEditorView view = openEditor("cat");
        checkbox(view, "Can hold things").setValue(false);

        save(view);

        assertThat(notificationText()).contains("still holds 1 thing(s)");
        assertThat(hall.getItemContainerData().getItems().get(1)).isSameAs(cat);
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void untickingCanHoldThings_isRefusedWhileACommandUsesTheContents() {
        cat.getItems().clear();
        CommandData command = TestSupporter.createCommand("give", vocabulary);
        command.addAction(new MoveItemActionData("lamp", "cat"));
        adventure.getWorkflowData().getCommands().add(command);
        ItemEditorView view = openEditor("cat");
        checkbox(view, "Can hold things").setValue(false);

        save(view);

        assertThat(notificationText()).contains("1 command(s) use its contents");
        verify(adventureService, never()).saveAdventureData(any());
    }

    @Test
    void commandsOfAHeldItem_canBeOpened() {
        BeforeEnterEvent event = event("coin");

        assertThat(AdventureRouteResolver.resolveItemOrForward(adventure, event)).contains(coin);
        verify(event, never()).forwardTo(eq(AllItemsMenuView.class), any(RouteParameters.class));
    }

    private ItemContainerData holder(String aNoun) {
        ItemContainerData holder = new ItemContainerData(aNoun);
        TestSupporter.createItem(aNoun, aNoun, vocabulary).copyAttributesTo(holder);
        return holder;
    }

    private BeforeEnterEvent event(String anItemId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        List<RouteParam> params = new ArrayList<>(List.of(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), anItemId)));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params.toArray(RouteParam[]::new)));
        when(event.getLocation()).thenReturn(new Location(ITEMS_PATH));
        return event;
    }

    private ItemEditorView openEditor(String anItemId) {
        ItemEditorView view = new ItemEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(event(anItemId));
        return view;
    }

    private ItemEditorView openNewItemIn(ItemContainerData aHolder) {
        ItemEditorView view = new ItemEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1")));
        when(event.getLocation()).thenReturn(
                new Location(ITEMS_PATH + "/new", ItemEditorView.newItemIn(aHolder, false)));
        view.beforeEnter(event);
        return view;
    }

    private ItemContentsMenuView openContents(String aHolderId) {
        ItemContentsMenuView view = new ItemContentsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(event(aHolderId));
        return view;
    }

    private void save(Component aView) {
        test(button(aView, "Save")).click();
    }

    private Button button(Component aView, String aText) {
        return find(Button.class, aView).withText(aText).single();
    }

    private Checkbox checkbox(Component aView, String aLabel) {
        return find(Checkbox.class, aView).all().stream().filter(box -> aLabel.equals(box.getLabel()))
                                          .findFirst().orElseThrow();
    }

    private IntegerField number(Component aView, String aLabel) {
        return find(IntegerField.class, aView).all().stream().filter(field -> aLabel.equals(field.getLabel()))
                                              .findFirst().orElseThrow();
    }

    private String notificationText() {
        return test(find(Notification.class).single()).getText();
    }

    private List<Object> requestedStepBackPaths() {
        return getExecutedJavaScript().getExecutions().stream()
                 .filter(execution -> execution.getExpression().contains("stepBackTo"))
                 .map(execution -> execution.getParameters().getFirst())
                 .toList();
    }

    @Test
    void changingWhetherAnItemHolds_keepsItsOrders() {
        lamp.setOrdersData(TestSupporter.createCommandProvider("chain", TestSupporter.createCommand("get", vocabulary)));
        ItemEditorView view = openEditor("lamp");
        checkbox(view, "Can hold things").setValue(true);
        save(view);
        ItemData holder = hall.getItemContainerData().getItems().getFirst();
        assertThat(holder.getOrdersData()).isSameAs(lamp.getOrdersData());

        ItemEditorView again = openEditor("lamp");
        checkbox(again, "Can hold things").setValue(false);
        save(again);

        assertThat(hall.getItemContainerData().getItems().getFirst().getOrdersData()).isSameAs(lamp.getOrdersData());
    }
    @Test
    void theOrdersButton_countsThem_andNeedsASavedItem() {
        lamp.setOrdersData(TestSupporter.createCommandProvider("chain", TestSupporter.createCommand("get", vocabulary)));

        assertThat(button(openEditor("lamp"), "Orders (1)").isEnabled()).isTrue();
        assertThat(button(openEditor("cat"), "Orders (0)").isEnabled()).isTrue();
        ItemEditorView unsaved = openNewItemIn(cat);
        assertThat(button(unsaved, "Orders (0)").isEnabled()).isFalse();
    }
}
