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

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Data integrity and persistence tests for DirectionEditorView.
 * Tests data validation, save operations, and service layer interactions.
 */
@ExtendWith(MockitoExtension.class)
class DirectionEditorViewDataIntegrityTest {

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

        locationData.getDirectionsData().add(directionData);
        view = new DirectionEditorView(adventureService, accessService);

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
        when(accessService.findAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        view.beforeEnter(event);
    }

    @Test
    void validateSave_withValidData_shouldCallAdventureService() {
        // given
        enterWithDirectionId("direction-1");

        // Create a valid direction view model
        DirectionViewModel directionViewModel = new DirectionViewModel(directionData);
        directionViewModel.setDestinationId("location-2");
        directionViewModel.setLocationId("location-1");
        directionViewModel.setAdventureId("adventure-1");

        // when
        view.validateSave(directionViewModel);

        // then
        verify(adventureService).saveAdventureData(adventureData);
        assertThat(adventureData.getLocationData().get("location-1").getDirectionsData()).contains(directionData);
    }

    @Test
    void directionData_shouldHaveCommandData() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        assertThat(directionData.getCommandData()).isNotNull();
        assertThat(directionData.getCommandData().getCommandDescription()).isNotNull();
    }

    @Test
    void directionData_shouldHaveDestinationId() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        assertThat(directionData.getDestinationId()).isEqualTo("location-2");
    }

    @Test
    void commandData_shouldSetActionNotNull() {
        // given
        CommandData commandData = new CommandData();
        MovePlayerActionData action = new MovePlayerActionData();
        action.setLocationId("location-2");

        // when
        commandData.addAction(action);

        // then
        assertThat(commandData.getActions()).isNotEmpty();
        assertThat(((MovePlayerActionData) commandData.getActions().getFirst()).getLocationId()).isEqualTo("location-2");
    }

    @Test
    void commandData_shouldThrowExceptionForNullAction() {
        // given
        CommandData commandData = new CommandData();

        // when/then
        assertThatThrownBy(() -> commandData.addAction(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Action cannot be null");
    }

    @Test
    void directionData_shouldHaveDescriptionData() {
        // when
        enterWithDirectionId("direction-1");

        // then
        assertThat(directionData.getDescriptionData()).isNotNull();
        assertThat(directionData.getDescriptionData().getShortDescription()).isEqualTo("Go north");
        assertThat(directionData.getDescriptionData().getLongDescription()).isEqualTo("You can go north");
    }

    @Test
    void commandDescription_shouldHaveVerb() {
        // when
        enterWithDirectionId("direction-1");

        // then
        CommandDescriptionData desc = directionData.getCommandData().getCommandDescription();
        assertThat(desc.getVerb()).isNotNull();
        assertThat(desc.getVerb().getText()).isEqualTo("go");
        assertThat(desc.getVerb().getType()).isEqualTo(Word.Type.VERB);
    }

    @Test
    void commandDescription_canHaveNoun() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        CommandDescriptionData desc = directionData.getCommandData().getCommandDescription();
        assertThat(desc.getNoun()).isNotNull();
        assertThat(desc.getNoun().getText()).isEqualTo("north");
        assertThat(desc.getNoun().getType()).isEqualTo(Word.Type.NOUN);
    }

    @Test
    void locationData_shouldContainDirection() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        assertThat(locationData.getDirectionsData()).contains(directionData);
        assertThat(locationData.getDirectionsData()).hasSize(1);
    }

    @Test
    void adventureData_shouldContainBothLocations() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        assertThat(adventureData.getLocationData()).hasSize(2);
        assertThat(adventureData.getLocationData()).containsKey("location-1");
        assertThat(adventureData.getLocationData()).containsKey("location-2");
    }

    @Test
    void vocabulary_shouldContainRequiredWords() {
        //given
        // when
        enterWithDirectionId("direction-1");

        // then
        Collection<Word> words = vocabularyData.getWords();
        assertThat(words).hasSize(3);
        assertThat(words.stream().map(Word::getText)).contains("go", "north", "dark");
    }

    @Test
    void directionId_shouldBeUnique() {
        // given
        DirectionData direction2 = new DirectionData();
        direction2.setId(UUID.randomUUID().toString());

        // then
        assertThat(directionData.getId()).isNotEqualTo(direction2.getId());
    }
}
