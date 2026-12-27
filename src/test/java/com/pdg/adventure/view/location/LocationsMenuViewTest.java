package com.pdg.adventure.view.location;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventuresMenuView;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;

class LocationsMenuViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private LocationsMenuView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new LocationsMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static BeforeEnterEvent eventWithAdventureId(String adventureId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureId)));
        return event;
    }

    @Test
    void beforeEnter_validAdventureId_populatesLocationsGrid() {
        LocationData location = new LocationData();
        location.setId("loc-1");
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        Grid<?> grid = find(Grid.class, view).single();
        assertThat(test(grid).size()).isEqualTo(1);
    }

    @Test
    void beforeEnter_gridShowsCommandCountAsRightmostColumn() {
        LocationData location = new LocationData();
        location.setId("loc-1");
        Word verb = new Word("open", Word.Type.VERB);
        location.getCommandProviderData().add(new CommandData(new CommandDescriptionData(verb, null, null)));
        location.getCommandProviderData().add(new CommandData(new CommandDescriptionData(verb, null, null)));
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(Map.of("loc-1", location));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        Grid<?> grid = find(Grid.class, view).single();
        var visibleColumns = grid.getColumns().stream().filter(Grid.Column::isVisible).toList();
        int lastColumn = visibleColumns.size() - 1;
        Component header = visibleColumns.get(lastColumn).getHeaderComponent();
        assertThat(header).isInstanceOf(Span.class);
        assertThat(((Span) header).getText()).isEqualTo("Commands");
        assertThat(test(grid).getCellText(0, lastColumn)).isEqualTo("2");
    }

    @Test
    void beforeEnter_unknownAdventureId_forwardsToAdventuresMenuView() {
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithAdventureId("missing");

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Adventure not found or access denied: missing");
    }

    private void enterAdventure(String anId) {
        AdventureData adventure = new AdventureData();
        adventure.setId(anId);
        when(accessService.findEditableAdventureById(eq(anId), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithAdventureId(anId));
    }

    @Test
    void theWorldButton_sitsJustAboveEditLocation() {
        Button world = find(Button.class, view).withText("The World").single();
        Button edit = find(Button.class, view).withText("Edit Location").single();

        var column = world.getParent().orElseThrow();
        assertThat(edit.getParent()).contains(column);
        assertThat(column.getChildren().toList()).containsSubsequence(world, edit);
        assertThat(column.getElement().indexOfChild(edit.getElement()))
                .isEqualTo(column.getElement().indexOfChild(world.getElement()) + 1);
    }

    @Test
    void theWorldButton_opensTheMapOfTheAdventure() {
        enterAdventure("adv-1");
        List<String> paths = new ArrayList<>();
        UI.getCurrent().addBeforeLeaveListener(event -> {
            assertThat(event.getNavigationTarget()).isEqualTo(LocationMapView.class);
            paths.add(event.getLocation().getPath());
            event.postpone(); // the map itself needs services that are not here
        });

        test(find(Button.class, view).withText("The World").single()).click();

        assertThat(paths).containsExactly("author/adventures/adv-1/map");
    }

    @Test
    void aUsedEntry_isNotDeletedAndSaysWhy() {
        LocationData cave = new LocationData();
        cave.setId("loc-1");
        cave.getDescriptionData().setShortDescription("a damp cave");
        MovePlayerActionData goThere = new MovePlayerActionData();
        goThere.setLocationId("loc-1");
        CommandData command = new CommandData(new CommandDescriptionData(new Word("jump", Word.Type.VERB), null, null));
        command.addAction(goThere);
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setLocationData(new java.util.HashMap<>(Map.of("loc-1", cave)));
        adventure.getWorkflowData().getWorkflowOne().add(command);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithAdventureId("adv-1"));

        view.list().requestDelete(new LocationDescriptionAdapter(cave, 1));

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Cannot delete location 'a damp cave' because it is still referenced 1 time(s). "
                           + "Please remove those references first.");
        assertThat(adventure.getLocationData()).containsKey("loc-1");
    }

    @Test
    void theDeleteQuestion_namesTheLocationByItsShortDescription() {
        LocationData cave = new LocationData();
        cave.setId("loc-1");
        cave.getDescriptionData().setShortDescription("a damp cave");
        enterAdventure("adv-1");

        view.list().requestDelete(new LocationDescriptionAdapter(cave, 0));

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getText())
                .isEqualTo("Are you sure you want to delete location 'a damp cave'?");
    }

    @Test
    void theLocationUsage_namesTheLocationByItsNounWithoutAShortDescription() {
        LocationData cave = new LocationData();
        cave.setId("loc-1");
        cave.getDescriptionData().setNoun(new Word("cave", Word.Type.NOUN));
        enterAdventure("adv-1");

        view.list().showUsages(new LocationDescriptionAdapter(cave, 0));

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getHeader()).isEqualTo("Location Usage: cave");
    }

    @Test
    void aLocationWithoutAnyName_isNamedByItsId() {
        LocationData nameless = new LocationData();
        nameless.setId("loc-1");
        enterAdventure("adv-1");

        view.list().showUsages(new LocationDescriptionAdapter(nameless, 0));

        assertThat(test(find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single()).getHeader()).isEqualTo("Location Usage: loc-1");
    }
}
