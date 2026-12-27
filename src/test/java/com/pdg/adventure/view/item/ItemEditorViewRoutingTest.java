package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;

class ItemEditorViewRoutingTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private ItemEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new ItemEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static BeforeEnterEvent eventWithParams(RouteParam... params) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params));
        when(event.getLocation()).thenReturn(new Location(""));
        return event;
    }

    @Test
    void beforeEnter_validIds_populatesFormFromResolvedItem() {
        ItemData item = new ItemData();
        item.setId("item-1");
        item.getDescriptionData().setShortDescription("a rusty key");
        ItemContainerData container = new ItemContainerData("loc-1");
        container.setItems(List.of(item));
        LocationData location = new LocationData();
        location.setId("loc-1");
        location.setItemContainerData(container);
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), "item-1")));

        assertThat(find(TextField.class, view).withValue("item-1").exists()).isTrue();
        assertThat(find(TextField.class, view).withValue("adv-1").exists()).isTrue();
        assertThat(view.getPageTitle()).isEqualTo("Edit Item: a rusty key (in Location loc-1)");
    }

    @Test
    void beforeEnter_unknownAdventureId_forwardsToAdventuresMenuView() {
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing"));

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Adventure not found or access denied: missing");
    }

    @Test
    void beforeEnter_withAMissingItemReferenceInTheLocation_stillOpensTheItem() {
        VocabularyData vocabulary = new VocabularyData();
        ItemData key = TestSupporter.createItem("item-1", "key", vocabulary);
        // a DBRef that cannot be resolved shows up as null in the container
        AdventureData adventure = TestSupporter.createAdventure("adv-1", vocabulary,
                TestSupporter.createLocation("loc-1", null, key));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), "item-1")));

        assertThat(view.getPageTitle()).isEqualTo("Edit Item: a key (in Location loc-1)");
    }

    /** A hall with a key and a cat that holds nothing yet; nothing in the pocket, nothing unplaced. */
    private AdventureData openableAdventure() {
        VocabularyData vocabulary = new VocabularyData();
        ItemContainerData cat = new ItemContainerData("cat");
        TestSupporter.createItem("cat", "cat", vocabulary).copyAttributesTo(cat);
        AdventureData adventure = TestSupporter.createAdventure("adv-1", vocabulary,
                TestSupporter.createLocation("hall", null, TestSupporter.createItem("key", "key", vocabulary), cat));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        return adventure;
    }

    private static BeforeEnterEvent newItemEvent(QueryParameters aQuery) {
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"));
        when(event.getLocation()).thenReturn(new Location("author/adventures/adv-1/items/new", aQuery));
        return event;
    }

    /** Opens the editor for a new item, picks a noun and saves. */
    private void saveNewItemIn(AdventureData anAdventure, ItemContainerData aContainerOrNull) {
        view.beforeEnter(newItemEvent(ItemEditorView.newItemIn(aContainerOrNull, false)));
        assertThat(view.getPageTitle()).isEqualTo("New Item");
        find(VocabularyPickerField.class, view).all().stream().filter(field -> "Noun".equals(field.getLabel()))
                .findFirst().orElseThrow().setValue(anAdventure.getVocabularyData().findWord("key").orElseThrow());

        test(find(Button.class, view).withText("Save").single()).click();

        verify(adventureService).saveAdventureData(anAdventure);
    }

    @Test
    void newItem_withoutIn_isNotPlaced() {
        AdventureData adventure = openableAdventure();

        saveNewItemIn(adventure, null);

        assertThat(adventure.getUnplacedItems().getItems()).singleElement().satisfies(item -> {
            assertThat(item.getParentContainerId()).isEqualTo(adventure.getUnplacedItems().getId());
            assertThat(item.getLocationId()).isNull();
            assertThat(item.getAdventureId()).isEqualTo("adv-1");
        });
    }

    @Test
    void newItem_inALocationWithAMissingItemReference_isPutThere() {
        AdventureData adventure = openableAdventure();
        ItemContainerData hall = adventure.getLocationData().get("hall").getItemContainerData();

        saveNewItemIn(adventure, hall);

        assertThat(hall.getItems()).hasSize(4);
        assertThat(hall.getItems().getLast().getParentContainerId()).isEqualTo(hall.getId());
        assertThat(hall.getItems().getLast().getLocationId()).isEqualTo("hall");
    }

    @Test
    void newItem_inAHolder_isPutThere() {
        AdventureData adventure = openableAdventure();
        ItemContainerData cat = ItemPlacement.findContainer(adventure, "cat").orElseThrow();

        saveNewItemIn(adventure, cat);

        assertThat(cat.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getParentContainerId()).isEqualTo("cat");
            assertThat(item.getLocationId()).isEqualTo("hall");
        });
    }

    @Test
    void newItem_inThePocket_isPutThere() {
        AdventureData adventure = openableAdventure();

        saveNewItemIn(adventure, adventure.getPlayerPocket());

        assertThat(adventure.getPlayerPocket().getItems()).singleElement().satisfies(item -> {
            assertThat(item.getParentContainerId()).isEqualTo(adventure.getPlayerPocket().getId());
            assertThat(item.getLocationId()).isNull();
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void newItem_inAHolderOutsideTheLocations_isPutThere(boolean anInThePocket) {
        AdventureData adventure = openableAdventure();
        ItemContainerData bag = new ItemContainerData("bag");
        TestSupporter.createItem("bag", "bag", adventure.getVocabularyData()).copyAttributesTo(bag);
        if (anInThePocket) {
            adventure.getPlayerPocket().getItems().add(bag);
        } else {
            TestSupporter.addUnplaced(adventure, bag);
        }

        saveNewItemIn(adventure, bag);

        assertThat(bag.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getParentContainerId()).isEqualTo("bag");
            assertThat(item.getLocationId()).isNull();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "key", ""})
    void newItem_inAnUnknownContainer_forwardsToAllItems(String aContainerId) {
        openableAdventure();
        BeforeEnterEvent event = newItemEvent(QueryParameters.of("in", aContainerId));

        view.beforeEnter(event);

        verify(event).forwardTo(AllItemsMenuView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        verify(adventureService, never()).saveAdventureData(any());
        FlashNotifier.showPending();
        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Container not found or access denied: " + aContainerId);
    }

    @Test
    void anUnknownItem_forwardsToAllItems() {
        openableAdventure();
        BeforeEnterEvent event = eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), "missing"));

        view.beforeEnter(event);

        verify(event).forwardTo(AllItemsMenuView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        verify(adventureService, never()).saveAdventureData(any());
    }
}
