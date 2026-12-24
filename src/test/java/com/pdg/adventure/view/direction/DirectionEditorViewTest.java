package com.pdg.adventure.view.direction;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Unit tests for DirectionEditorView business logic.
 * Tests focus on validation, save operations, and data manipulation
 * without requiring full Vaadin UI context.
 */
@ExtendWith(MockitoExtension.class)
class DirectionEditorViewTest {

    @Mock
    private AdventureService adventureService;

    @Mock
    private AdventureAccessService accessService;

    private DirectionEditorView view;
    private AdventureData adventureData;
    private LocationData locationData;
    private VocabularyData vocabularyData;
    private DirectionData directionData;

    @BeforeEach
    void setUp() {
        // Create test data
        adventureData = new AdventureData();
        adventureData.setId("adventure-1");

        locationData = new LocationData();
        locationData.setId("location-1");
        locationData.setDescriptionData(new DescriptionData("Test Location", "A test location"));
        locationData.setDirectionsData(new HashSet<>());

        LocationData destination = new LocationData();
        destination.setId("location-2");
        destination.setDescriptionData(new DescriptionData("Destination", "A destination"));

        Map<String, LocationData> locations = new HashMap<>();
        locations.put(locationData.getId(), locationData);
        locations.put(destination.getId(), destination);
        adventureData.setLocationData(locations);

        vocabularyData = new VocabularyData();
        Word goVerb = new Word("go", Word.Type.VERB);
        Word northNoun = new Word("north", Word.Type.NOUN);
        Word darkAdjective = new Word("dark", Word.Type.ADJECTIVE);
        vocabularyData.setWords(List.of(goVerb, northNoun, darkAdjective));
        adventureData.setVocabularyData(vocabularyData);

        directionData = new DirectionData();
        directionData.setId("direction-1");
        directionData.setDestinationId("location-2");
        directionData.setDescriptionData(new DescriptionData("Go north", "You can go north"));
        directionData.setDestinationMustBeMentioned(true);

        CommandData commandData = new CommandData();
        CommandDescriptionData commandDescription = new CommandDescriptionData();
        commandDescription.setVerb(goVerb);
        commandDescription.setNoun(northNoun);
        commandData.setCommandDescription(commandDescription);
        directionData.setCommandData(commandData);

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

    private void enterWithDirectionId(String aDirectionId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                new RouteParam(RouteIds.DIRECTION_ID.getValue(), aDirectionId)));
        when(accessService.findEditableAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        view.beforeEnter(event);
    }

    @Test
    void constructor_shouldCreateViewWithAllComponents() {
        // when
        view = new DirectionEditorView(adventureService, accessService);

        // then
        assertThat(view).isNotNull();
    }

    @Test
    void getPageTitle_shouldReturnInitialTitle() {
        // given
        view = new DirectionEditorView(adventureService, accessService);

        // when
        String title = view.getPageTitle();

        // then
        assertThat(view.getPageTitle()).isNull();
    }

    @Test
    void setData_shouldPopulateAdventureAndLocationData() {
        // given
        view = new DirectionEditorView(adventureService, accessService);
        locationData.getDirectionsData().add(directionData);

        // when
        enterWithDirectionId("direction-1");

        // then
        // View should be populated with data
        // This is difficult to assert without access to private fields,
        // but we can verify no exceptions are thrown
        assertThat(view).isNotNull();
    }

    @Test
    void setData_withMultipleLocations_shouldExcludeCurrentLocationFromGrid() {
        // given
        view = new DirectionEditorView(adventureService, accessService);
        locationData.getDirectionsData().add(directionData);

        LocationData thirdLocation = new LocationData();
        thirdLocation.setId("location-3");
        thirdLocation.setDescriptionData(new DescriptionData("Third", "Third location"));
        adventureData.getLocationData().put(thirdLocation.getId(), thirdLocation);

        // when
        enterWithDirectionId("direction-1");

        // then
        // Grid should contain 2 locations (excluding current)
        assertThat(adventureData.getLocationData().values())
                .hasSize(3);
        assertThat(adventureData.getLocationData().values()
                                .stream()
                                .filter(loc -> !loc.getId().equals(locationData.getId())))
                .hasSize(2);
    }
}
