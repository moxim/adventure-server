package com.pdg.adventure.view.direction;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.location.LocationsMenuView;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;

class DirectionEditorViewRoutingTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private DirectionEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new DirectionEditorView(adventureService, accessService);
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
    void beforeEnter_validIds_populatesDestinationGridFromResolvedAdventure() {
        LocationData otherLocation = new LocationData();
        otherLocation.setId("loc-2");
        LocationData location = new LocationData();
        location.setId("loc-1");
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location, "loc-2", otherLocation));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithParams(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1")));

        Grid<?> destinationGrid = find(Grid.class, view).single();
        assertThat(test(destinationGrid).size()).isEqualTo(2);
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

    private AdventureData adventureWithDirectionTo(String aDestinationId) {
        LocationData location = new LocationData();
        location.setId("loc-1");
        location.setDescriptionData(new DescriptionData("Hall", "A hall"));
        location.setDirectionsData(new HashSet<>());
        LocationData otherLocation = new LocationData();
        otherLocation.setId("loc-2");
        otherLocation.setDescriptionData(new DescriptionData("Garden", "A garden"));
        Word go = new Word("go", Word.Type.VERB);
        VocabularyData vocabulary = new VocabularyData();
        vocabulary.setWords(List.of(go));
        DirectionData direction = new DirectionData();
        direction.setId("dir-1");
        direction.setDestinationId(aDestinationId);
        direction.setDescriptionData(new DescriptionData("Go on", "You can go on"));
        direction.setCommandData(new CommandData(new CommandDescriptionData(go, null, null)));
        location.getDirectionsData().add(direction);
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(new HashMap<>(Map.of("loc-1", location, "loc-2", otherLocation)));
        adventure.setVocabularyData(vocabulary);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithParams(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1"),
                                         new RouteParam(RouteIds.LOCATION_ID.getValue(), "loc-1"),
                                         new RouteParam(RouteIds.DIRECTION_ID.getValue(), "dir-1")));
        return adventure;
    }

    private void changeTheShortDescriptionAndSave() {
        test(find(TextArea.class, view).all().getFirst()).setValue("Go on, if you dare");
        test(find(Button.class, view).withText("Save").single()).click();
    }

    private void assertLeavingIsPostponed() {
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);
        verify(leaving).postpone();
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the direction")
    void aFailedSave_tellsTheAuthor() {
        adventureWithDirectionTo("loc-2");
        doThrow(new IllegalStateException("no connection")).when(adventureService).saveAdventureData(any());

        changeTheShortDescriptionAndSave();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not save the direction: no connection");
        assertLeavingIsPostponed();
    }

    @Test
    void cancellingTheLoopQuestion_savesNothingAndStaysUnsaved() {
        adventureWithDirectionTo("loc-1");

        changeTheShortDescriptionAndSave();
        test(find(ConfirmDialog.class).single()).cancel();

        verify(adventureService, never()).saveAdventureData(any());
        assertLeavingIsPostponed();
    }
}
