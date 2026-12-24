package com.pdg.adventure.view.command;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.*;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.item.ItemEditorView;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/** The Orders of an item are edited like its commands, in a table of their own. */
class OrderViewsTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private VocabularyData vocabulary;
    private AdventureData adventure;
    private ItemData cat;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        vocabulary = new VocabularyData();
        cat = TestSupporter.createItem("cat", "cat", vocabulary);
        cat.setCommandProviderData(
                TestSupporter.createCommandProvider("chain-1", TestSupporter.createCommand("stroke", vocabulary)));
        cat.setOrdersData(
                TestSupporter.createCommandProvider("order-1", TestSupporter.createCommand("get", vocabulary)));
        adventure = TestSupporter.createAdventure("adventure-1", vocabulary,
                                                  TestSupporter.createLocation("location-1", cat));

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
    void theList_showsOnlyTheOrders() {
        OrdersMenuView view = openList();

        Grid<CommandData> grid = grid(view);
        assertThat(test(grid).size()).isEqualTo(1);
        assertThat(test(grid).getRow(0).getCommandDescription().getVerb().getText()).isEqualTo("get_verb");
        assertThat(view.getPageTitle()).startsWith("Orders for ");
    }

    @Test
    void deletingAnOrder_leavesTheCommandsAlone() {
        OrdersMenuView view = openList();

        view.deleteCommand(test(grid(view)).getRow(0));

        assertThat(cat.getOrdersData().countCommands()).isZero();
        assertThat(cat.getCommandProviderData().countCommands()).isEqualTo(1);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void aNewOrder_startsWithAFreeNounAndAdjective_andGoesIntoTheOrders() {
        OrderEditorView view = openEditor();
        assertThat(view.getPageTitle()).isEqualTo("New Order");
        assertThat(view.getNounSelector().getValue()).isNull();
        assertThat(view.getNounSelector().isReadOnly()).isFalse();
        assertThat(view.getAdjectiveSelector().isReadOnly()).isFalse();
        Word verb = vocabulary.findWord("get_verb").orElseThrow();
        view.getNounSelector().setValue(vocabulary.findWord(VocabularyData.WILDCARD_NOUN).orElseThrow());
        verbSelector(view).setValue(verb);

        test(button(view, "Save")).click();

        assertThat(cat.getOrdersData().countCommands()).isEqualTo(2);
        assertThat(cat.getCommandProviderData().countCommands()).isEqualTo(1);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void savingAnOrderWithTheNewWildcard_savesAVocabularyThatHoldsIt() {
        assertThat(vocabulary.findWord(VocabularyData.WILDCARD_NOUN)).isEmpty();
        OrderEditorView view = openEditor();
        view.getNounSelector().setValue(vocabulary.findWord(VocabularyData.WILDCARD_NOUN).orElseThrow());
        verbSelector(view).setValue(vocabulary.findWord("get_verb").orElseThrow());

        test(button(view, "Save")).click();

        ArgumentCaptor<AdventureData> saved = ArgumentCaptor.forClass(AdventureData.class);
        verify(adventureService).saveAdventureData(saved.capture());
        assertThat(saved.getValue().getVocabularyData().findWord(VocabularyData.WILDCARD_NOUN)).isPresent();
        assertThat(TestSupporter.wordsOutsideVocabulary(saved.getValue())).isEmpty();
    }

    @Test
    void theNounPicker_offersTheWildcard() {
        OrderEditorView view = openEditor();

        assertThat(view.getNounSelector().getListDataView().getItems()).extracting(Word::getText)
                                                                      .contains(VocabularyData.WILDCARD_NOUN);
    }

    @Test
    void doubleClickAndCreate_openTheOrderEditor() {
        OrdersMenuView view = openList();
        Button create = button(view, "Create");
        var tester = test(grid(view));
        UI ui = UI.getCurrent();
        UI navigator = mock(UI.class);
        UI.setCurrent(navigator);
        try {
            create.click();
            tester.doubleClickRow(0);
        } finally {
            UI.setCurrent(ui);
        }

        verify(navigator, times(2)).navigate(eq(OrderEditorView.class), any(RouteParameters.class),
                                             any(QueryParameters.class));
    }

    @Test
    void back_fromTheEditor_returnsToTheOrders_andFromThereToTheItem() {
        OrderEditorView editor = openEditor();
        OrdersMenuView list = openList();

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            button(editor, "Back").click();
            button(list, "Back").click();

            navigation.verify(() -> HistoryNavigation.navigateUp(eq(OrdersMenuView.class), eq(itemRoute()),
                                                                 any(QueryParameters.class), anyBoolean()));
            navigation.verify(() -> HistoryNavigation.navigateUp(ItemEditorView.class, itemRoute(),
                                                                 QueryParameters.empty(), false));
        }
    }

    @Test
    void anOrderOfAnUnplacedItem_isSavedAndLeadsBackToItsOrders() {
        adventure.getLocationData().get("location-1").getItemContainerData().getItems().remove(cat);
        TestSupporter.addUnplaced(adventure, cat);
        OrderEditorView view = openEditor();
        view.getNounSelector().setValue(vocabulary.findWord(VocabularyData.WILDCARD_NOUN).orElseThrow());
        verbSelector(view).setValue(vocabulary.findWord("get_verb").orElseThrow());
        Button save = button(view, "Save");

        try (MockedStatic<HistoryNavigation> navigation = mockStatic(HistoryNavigation.class)) {
            save.click();

            navigation.verify(() -> HistoryNavigation.navigateUp(eq(OrdersMenuView.class), eq(itemRoute()),
                                                                 any(QueryParameters.class), anyBoolean()));
        }
        verify(adventureService).saveAdventureData(adventure);
        assertThat(cat.getOrdersData().countCommands()).isEqualTo(2);
    }

    private static RouteParameters itemRoute() {
        return RouteIds.item("adventure-1", "cat");
    }

    private static BeforeEnterEvent entry() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(itemRoute());
        when(event.getLocation()).thenReturn(new Location("author/adventures/adventure-1"));
        return event;
    }

    private OrdersMenuView openList() {
        OrdersMenuView view = new OrdersMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(entry());
        return view;
    }

    private OrderEditorView openEditor() {
        OrderEditorView view = new OrderEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
        view.beforeEnter(entry());
        return view;
    }

    @SuppressWarnings("unchecked")
    private Grid<CommandData> grid(Component aView) {
        return find(Grid.class, aView).single();
    }

    private Button button(Component aView, String aText) {
        return find(Button.class, aView).withText(aText).single();
    }

    private com.pdg.adventure.view.component.VocabularyPickerField verbSelector(Component aView) {
        return find(com.pdg.adventure.view.component.VocabularyPickerField.class, aView).all().stream()
                .filter(field -> "Verb".equals(field.getLabel())).findFirst().orElseThrow();
    }
}
