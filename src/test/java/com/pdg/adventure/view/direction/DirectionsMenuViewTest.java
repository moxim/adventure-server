package com.pdg.adventure.view.direction;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.location.LocationsMenuView;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;

class DirectionsMenuViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private DirectionsMenuView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new DirectionsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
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

    @Test
    void beforeEnter_validIds_populatesDirectionsGrid() {
        DirectionData direction = new DirectionData();
        direction.setId("dir-1");
        LocationData location = new LocationData();
        location.setId("loc-1");
        location.getDescriptionData().setShortDescription("the old jetty");
        location.setDirectionsData(Set.of(direction));
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1")));

        assertThat(view.getPageTitle()).isEqualTo("Exits for the old jetty");
        Grid<?> grid = find(Grid.class, view).single();
        assertThat(test(grid).size()).isEqualTo(1);
    }

    @Test
    void beforeEnter_unknownAdventureId_forwardsToAdventuresMenuView() {
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1"));

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Adventure not found or access denied: missing");
    }

    @Test
    void beforeEnter_unknownLocationId_forwardsToLocationsMenuViewForThatAdventure() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of());
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        BeforeEnterEvent event = eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "missing"));

        view.beforeEnter(event);

        verify(event).forwardTo(LocationsMenuView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Location not found or access denied: missing");
    }

    // Delete goes through a GridContextMenu item click, which a browserless test can't drive
    // reliably, so these build the confirmation dialog directly (package-private for this) and
    // drive it as a user would: open, then confirm or cancel.
    private LocationData enterLocationWithOneExit(DirectionData aDirection) {
        aDirection.setId("dir-1");
        aDirection.getCommandData().setCommandDescription(new CommandDescriptionData("go|north|"));
        LocationData location = new LocationData();
        location.setId("loc-1");
        location.getDescriptionData().setShortDescription("the old jetty");
        // Mutable: deleting removes from the set.
        location.setDirectionsData(new HashSet<>(Set.of(aDirection)));
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1")));
        return location;
    }

    @SuppressWarnings("unchecked")
    private DirectionDescriptionAdapter onlyAdapterInGrid() {
        Grid<DirectionDescriptionAdapter> grid = (Grid<DirectionDescriptionAdapter>) find(Grid.class, view).single();
        return test(grid).getRow(0);
    }

    @Test
    void deleteConfirmDialog_asksFirst_andDeletesNothingUntilConfirmed() {
        DirectionData direction = new DirectionData();
        LocationData location = enterLocationWithOneExit(direction);

        ConfirmDialog dialog = view.buildDeleteConfirmDialog(onlyAdapterInGrid());
        UI.getCurrent().add(dialog);
        dialog.open();

        assertThat(test(dialog).getHeader()).isEqualTo("Delete Exit");
        assertThat(test(dialog).getText()).contains("go north");
        verify(adventureService, never()).saveAdventureData(any());
        assertThat(location.getDirectionsData()).containsExactly(direction);
    }

    @Test
    void confirmingDeleteDialog_removesTheExitAndSavesTheAdventure() {
        DirectionData direction = new DirectionData();
        LocationData location = enterLocationWithOneExit(direction);

        ConfirmDialog dialog = view.buildDeleteConfirmDialog(onlyAdapterInGrid());
        UI.getCurrent().add(dialog);
        dialog.open();
        test(dialog).confirm();

        assertThat(location.getDirectionsData()).isEmpty();
        verify(adventureService).saveAdventureData(
                argThat(saved -> saved.getLocationData().get(location.getId()) == location));
        Grid<?> grid = find(Grid.class, view).single();
        assertThat(test(grid).size()).isZero();
    }

    @Test
    void cancelingDeleteDialog_deletesNothing() {
        DirectionData direction = new DirectionData();
        LocationData location = enterLocationWithOneExit(direction);

        ConfirmDialog dialog = view.buildDeleteConfirmDialog(onlyAdapterInGrid());
        UI.getCurrent().add(dialog);
        dialog.open();
        test(dialog).cancel();

        assertThat(location.getDirectionsData()).containsExactly(direction);
        verify(adventureService, never()).saveAdventureData(any());
    }
}
