package com.pdg.adventure.view.location;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.component.VocabularyPickerField;
import com.pdg.adventure.view.support.RouteIds;

class LocationEditorViewBrowserlessTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private AdventureData adventureData;
    private LocationData locationData;
    private LocationEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);
        adventureData = buildAdventureData();
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        view = new LocationEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private AdventureData buildAdventureData() {
        AdventureData data = new AdventureData();
        data.setId("adv-1");

        locationData = new LocationData();
        locationData.setId("loc-1");
        locationData.setLumen(50);
        Word noun = new Word("cave", Word.Type.NOUN);
        Word adjective = new Word("dark", Word.Type.ADJECTIVE);
        DescriptionData desc = new DescriptionData();
        desc.setNoun(noun);
        desc.setAdjective(adjective);
        desc.setShortDescription("The dark cave");
        desc.setLongDescription("A very dark cave.");
        locationData.setDescriptionData(desc);

        HashMap<String, LocationData> locations = new HashMap<>();
        locations.put(locationData.getId(), locationData);
        data.setLocationData(locations);

        VocabularyData vocab = new VocabularyData();
        vocab.setWords(List.of(noun, adjective));
        data.setVocabularyData(vocab);

        PictureData picture = new PictureData();
        picture.setId("pic-1");
        picture.setName("Treasure chest");
        HashMap<String, PictureData> pictures = new HashMap<>();
        pictures.put(picture.getId(), picture);
        data.setPictureData(pictures);

        return data;
    }

    private void enterWithLocationId(String locationId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        RouteParameters params = mock(RouteParameters.class);
        when(event.getRouteParameters()).thenReturn(params);
        when(params.get(RouteIds.ADVENTURE_ID.getValue())).thenReturn(Optional.of("adv-1"));
        when(params.get(RouteIds.LOCATION_ID.getValue())).thenReturn(Optional.ofNullable(locationId));
        view.beforeEnter(event);
    }

    @Test
    void view_hasManageCommandsButton() {
        enterWithLocationId(null);
        assertThat(find(Button.class, view).withText("Manage Commands").single()).isNotNull();
    }

    @Test
    void view_hasManageItemsButton() {
        enterWithLocationId(null);
        assertThat(find(Button.class, view).withText("Manage Items").single()).isNotNull();
    }

    @Test
    void view_hasManageExitsButton() {
        enterWithLocationId(null);
        assertThat(find(Button.class, view).withText("Manage Exits").single()).isNotNull();
    }

    @Test
    void numberOfCommandsField_isReadOnlyAndShowsCommandCount() {
        Word verb = new Word("open", Word.Type.VERB);
        locationData.getCommandProviderData().add(new CommandData(new CommandDescriptionData(verb, null, null)));
        locationData.getCommandProviderData().add(new CommandData(new CommandDescriptionData(verb, null, null)));

        enterWithLocationId("loc-1");

        IntegerField commands = find(IntegerField.class, view).withLabel("Number of commands").single();
        assertThat(commands.isReadOnly()).isTrue();
        assertThat(commands.getValue()).isEqualTo(2);
    }

    @Test
    void emptyOrOutOfRangeLumen_disablesSave() {
        enterWithLocationId("loc-1");
        Button save = find(Button.class, view).withText("Save").single();
        IntegerField lumen = find(IntegerField.class, view).withLabel("Lighting (Lumen)").single();

        lumen.setValue(60);
        assertThat(save.isEnabled()).isTrue();

        lumen.setValue(null);
        assertThat(save.isEnabled()).isFalse();

        lumen.setValue(-1);
        assertThat(save.isEnabled()).isFalse();

        lumen.setValue(101);
        assertThat(save.isEnabled()).isFalse();

        lumen.setValue(100);
        assertThat(save.isEnabled()).isTrue();
    }

    @Test
    void saveButton_isDisabled_afterSetData() {
        enterWithLocationId(null);
        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isFalse();
    }

    @Test
    void resetButton_isDisabled_afterSetData() {
        enterWithLocationId(null);
        assertThat(find(Button.class, view).withText("Reset").single().isEnabled()).isFalse();
    }

    @Test
    void beforeEnter_withLocationId_setsEditPageTitle() {
        enterWithLocationId("loc-1");
        assertThat(view.getPageTitle()).contains("Edit Location");
    }

    @Test
    void beforeEnter_withoutLocationId_setsNewPageTitle() {
        enterWithLocationId(null);
        assertThat(view.getPageTitle()).isEqualTo("New Location");
    }

    @Test
    void setData_withMatchingLocationId_populatesView() {
        enterWithLocationId("loc-1");

        // save should still be disabled (no changes yet)
        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isFalse();
    }

    @Test
    void shortDescriptionChange_enablesResetButton() {
        enterWithLocationId("loc-1");

        Button reset = find(Button.class, view).withText("Reset").single();
        assertThat(reset.isEnabled()).isFalse();

        TextArea shortDesc = find(TextArea.class, view).all().getFirst();
        test(shortDesc).setValue("Updated short description");

        assertThat(reset.isEnabled()).isTrue();
    }

    @Test
    void pictureSelector_listsTheAdventuresPictures() {
        enterWithLocationId(null);

        List<ComboBox> comboBoxes = find(ComboBox.class, view).all();
        ComboBox<?> pictureSelector = comboBoxes.stream()
                .filter(cb -> "Default Picture".equals(cb.getLabel()))
                .findFirst()
                .orElseThrow();
        assertThat(test(pictureSelector).getSuggestionItems()).hasSize(1);
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the location")
    void aFailedSave_tellsTheAuthor() {
        enterWithLocationId("loc-1");
        doThrow(new IllegalStateException("no connection")).when(adventureService).saveAdventureData(any());
        test(find(TextArea.class, view).all().getFirst()).setValue("Updated short description");

        test(find(Button.class, view).withText("Save").single()).click();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not save the location: no connection");
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);
        verify(leaving).postpone();
    }

    private IntegerField maxThings() {
        return find(IntegerField.class, view).withLabel("Maximum number of things").single();
    }

    @Test
    void aNewLocation_holds99Things() {
        enterWithLocationId(null);

        assertThat(maxThings().getValue()).isEqualTo(99);
    }

    @Test
    void aChangedMaximumNumberOfThings_isSaved() {
        enterWithLocationId("loc-1");
        test(maxThings()).setValue(12);

        test(find(Button.class, view).withText("Save").single()).click();

        verify(adventureService).saveAdventureData(adventureData);
        assertThat(adventureData.getLocationData().get("loc-1").getMaxItems()).isEqualTo(12);
    }

    @Test
    void anEmptyOrTooSmallMaximumNumberOfThings_disablesSave() {
        enterWithLocationId("loc-1");
        Button save = find(Button.class, view).withText("Save").single();
        maxThings().setValue(1);
        assertThat(save.isEnabled()).isTrue();

        maxThings().setValue(null);
        assertThat(save.isEnabled()).isFalse();
        assertThat(maxThings().getErrorMessage()).isEqualTo("Maximum number of things is required");

        maxThings().setValue(0);
        assertThat(save.isEnabled()).isFalse();
        assertThat(maxThings().getErrorMessage()).isEqualTo("It must be possible to hold at least one thing");
    }

    @Test
    void theReadOnlyCounts_standInTheRowOfAdjectiveAndNoun() {
        enterWithLocationId("loc-1");

        assertThat(find(VocabularyPickerField.class, view).withLabel("Adjective").single().getParent().orElseThrow()
                           .getChildren().map(component -> ((HasLabel) component).getLabel()))
                .containsExactly("Adjective", "Noun", "Number of exits", "Number of commands");
    }
}
