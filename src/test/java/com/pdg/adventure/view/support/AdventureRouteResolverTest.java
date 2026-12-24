package com.pdg.adventure.view.support;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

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
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.item.AllItemsMenuView;
import com.pdg.adventure.view.location.LocationsMenuView;

class AdventureRouteResolverTest extends BrowserlessTest {

    private AdventureAccessService accessService;

    @BeforeEach
    void setUp() {
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static BeforeEnterEvent eventWithParams(RouteParam... params) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(params));
        return event;
    }

    // --- resolveAdventure ---

    @Test
    void resolveAdventure_validId_returnsAdventure() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        when(accessService.findAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"));

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventure(event, accessService);

        assertThat(result).contains(adventure);
    }

    @Test
    void resolveAdventure_unknownId_returnsEmptyAndShowsNotification() {
        when(accessService.findAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing"));

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventure(event, accessService);

        assertThat(result).isEmpty();
        assertThat(find(Notification.class).all()).isEmpty();
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Adventure not found or access denied: missing");
    }

    @Test
    void resolveAdventure_missingRouteParam_returnsEmptyWithoutCallingAccessService() {
        BeforeEnterEvent event = eventWithParams();

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventure(event, accessService);

        assertThat(result).isEmpty();
        verify(accessService, never()).findAdventureById(any(), any());
    }

    // --- resolveLocation ---

    @Test
    void resolveLocation_validId_returnsLocation() {
        LocationData location = new LocationData();
        location.setId("loc-1");
        AdventureData adventure = new AdventureData();
        adventure.setLocationData(Map.of("loc-1", location));
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1"));

        Optional<LocationData> result = AdventureRouteResolver.resolveLocation(adventure, event);

        assertThat(result).contains(location);
    }

    @Test
    void resolveLocation_unknownId_returnsEmptyAndShowsNotification() {
        AdventureData adventure = new AdventureData();
        adventure.setLocationData(Map.of());
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.LOCATION_ID.getValue(), "missing"));

        Optional<LocationData> result = AdventureRouteResolver.resolveLocation(adventure, event);

        assertThat(result).isEmpty();
        assertThat(find(Notification.class).all()).isEmpty();
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Location not found or access denied: missing");
    }

    // --- resolveItem ---

    /** A key in the hall, a coin in a cat in the hall, a watch in the pocket and a ghost that is not placed. */
    private static AdventureData adventureWithItemsEverywhere() {
        VocabularyData vocabulary = new VocabularyData();
        ItemContainerData cat = new ItemContainerData("cat");
        TestSupporter.createItem("cat", "cat", vocabulary).copyAttributesTo(cat);
        cat.getItems().add(TestSupporter.createItem("coin", "coin", vocabulary));
        AdventureData adventure = TestSupporter.createAdventure("adv-1", vocabulary,
                TestSupporter.createLocation("hall", null, TestSupporter.createItem("key", "key", vocabulary), cat));
        adventure.getPlayerPocket().getItems().add(TestSupporter.createItem("watch", "watch", vocabulary));
        TestSupporter.addUnplaced(adventure, TestSupporter.createItem("ghost", "ghost", vocabulary));
        return adventure;
    }

    @ParameterizedTest
    @ValueSource(strings = {"key", "coin", "watch", "ghost"})
    void resolveItem_findsTheItemWhereverItIs(String anItemId) {
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ITEM_ID.getValue(), anItemId));

        Optional<ItemData> result = AdventureRouteResolver.resolveItem(adventureWithItemsEverywhere(), event);

        assertThat(result).map(ItemData::getId).contains(anItemId);
    }

    @Test
    void resolveItem_unknownId_returnsEmptyAndShowsNotification() {
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ITEM_ID.getValue(), "missing"));

        Optional<ItemData> result = AdventureRouteResolver.resolveItem(adventureWithItemsEverywhere(), event);

        assertThat(result).isEmpty();
        assertThat(find(Notification.class).all()).isEmpty();
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Item not found or access denied: missing");
    }

    // --- resolveAdventureOrForward ---

    @Test
    void resolveAdventureOrForward_validId_returnsAdventureWithoutForwarding() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"));

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);

        assertThat(result).contains(adventure);
        verify(event, never()).forwardTo(AdventuresMenuView.class);
    }

    // every editor view enters through resolveAdventureOrForward
    @Test
    void resolveAdventureOrForward_adventureTheUserMayOnlyPlay_returnsEmptyAndForwardsToAdventuresMenu() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        when(accessService.findAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"));

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);

        assertThat(result).isEmpty();
        verify(event).forwardTo(AdventuresMenuView.class);
        FlashNotifier.showPending();
        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Adventure not found or access denied: adv-1");
    }

    @Test
    void resolveAdventureOrForward_unknownId_returnsEmptyAndForwardsToAdventuresMenu() {
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing"));

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);

        assertThat(result).isEmpty();
        verify(event).forwardTo(AdventuresMenuView.class);
    }

    @Test
    void resolveAdventureOrForward_missingRouteParam_returnsEmptyAndForwardsToAdventuresMenu() {
        BeforeEnterEvent event = eventWithParams();

        Optional<AdventureData> result = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);

        assertThat(result).isEmpty();
        verify(event).forwardTo(AdventuresMenuView.class);
    }

    // --- resolveLocationOrForward ---

    @Test
    void resolveLocationOrForward_validId_returnsLocationWithoutForwarding() {
        LocationData location = new LocationData();
        location.setId("loc-1");
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1"));

        Optional<LocationData> result = AdventureRouteResolver.resolveLocationOrForward(adventure, event);

        assertThat(result).contains(location);
        verify(event, never()).forwardTo(eq(LocationsMenuView.class), any(RouteParameters.class));
    }

    @Test
    void resolveLocationOrForward_unknownId_returnsEmptyAndForwardsToLocationsMenuForAdventure() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of());
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.LOCATION_ID.getValue(), "missing"));

        Optional<LocationData> result = AdventureRouteResolver.resolveLocationOrForward(adventure, event);

        assertThat(result).isEmpty();
        verify(event).forwardTo(LocationsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
    }

    // --- resolveItemOrForward ---

    @Test
    void resolveItemOrForward_validId_returnsItemWithoutForwarding() {
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ITEM_ID.getValue(), "key"));

        Optional<ItemData> result = AdventureRouteResolver.resolveItemOrForward(adventureWithItemsEverywhere(), event);

        assertThat(result).map(ItemData::getId).contains("key");
        verify(event, never()).forwardTo(eq(AllItemsMenuView.class), any(RouteParameters.class));
    }

    @Test
    void resolveItemOrForward_unknownId_returnsEmptyAndForwardsToAllItems() {
        BeforeEnterEvent event = eventWithParams(new RouteParam(RouteIds.ITEM_ID.getValue(), "missing"));

        Optional<ItemData> result = AdventureRouteResolver.resolveItemOrForward(adventureWithItemsEverywhere(), event);

        assertThat(result).isEmpty();
        verify(event).forwardTo(AllItemsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
    }
}
