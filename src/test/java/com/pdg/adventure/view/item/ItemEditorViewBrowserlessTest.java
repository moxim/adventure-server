package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Browserless (UI-unit) tests for {@link ItemEditorView}, exercising the rendered component tree
 * with Vaadin's browserless test framework ({@code find()} queries and {@code test()} testers).
 *
 * <p>Focus is the "Commands" button added next to the "Is worn" checkbox: its presence, its
 * placement, and — crucially — that it is only enabled for an item that already exists in the
 * adventure. A new {@link ItemData} is born with a (ULID) id, so "is this an existing item?" can
 * only be answered by whether the route names one; these tests pin that behaviour.
 */
class ItemEditorViewBrowserlessTest extends BrowserlessTest {

    private static final String ITEM_ID = "item-1";

    private AdventureService adventureService;
    private AdventureAccessService accessService;

    private AdventureData adventureData;
    private LocationData locationData;
    private ItemData existingItem;
    private ItemEditorView view;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        adventureData = new AdventureData();
        adventureData.setId("adventure-1");

        locationData = new LocationData();
        locationData.setId("location-1");
        locationData.setDescriptionData(new DescriptionData("Test Location", "A test location"));

        ItemContainerData itemContainer = new ItemContainerData("container-1");
        itemContainer.setItems(new ArrayList<>());
        locationData.setItemContainerData(itemContainer);

        Map<String, LocationData> locations = new HashMap<>();
        locations.put(locationData.getId(), locationData);
        adventureData.setLocationData(locations);

        VocabularyData vocabularyData = new VocabularyData();
        Word sword = new Word("sword", Word.Type.NOUN);
        Word golden = new Word("golden", Word.Type.ADJECTIVE);
        vocabularyData.setWords(List.of(sword, golden));
        adventureData.setVocabularyData(vocabularyData);

        // A fully-described item that callers may add to the container to represent an existing item.
        existingItem = new ItemData();
        existingItem.setId(ITEM_ID);
        DescriptionData descData = new DescriptionData();
        descData.setNoun(sword);
        descData.setAdjective(golden);
        descData.setShortDescription("A golden sword");
        descData.setLongDescription("A magnificent golden sword");
        existingItem.setDescriptionData(descData);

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

    /** Simulate router navigation carrying (or omitting) an itemId, as the real app does. */
    private void enterWithItemId(String itemId) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        RouteParameters params = mock(RouteParameters.class);
        when(event.getRouteParameters()).thenReturn(params);
        when(event.getLocation()).thenReturn(new Location(""));
        when(params.get(RouteIds.ADVENTURE_ID.getValue())).thenReturn(Optional.of(adventureData.getId()));
        when(accessService.findEditableAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        when(params.get(RouteIds.ITEM_ID.getValue())).thenReturn(Optional.ofNullable(itemId));
        view.beforeEnter(event);
    }

    private Button commandsButton() {
        return find(Button.class, view).withText("Manage Commands").single();
    }

    private IntegerField lumenField() {
        return integerFieldLabelled("Lighting (Lumen)");
    }

    private IntegerField weightField() {
        return integerFieldLabelled("Weight");
    }

    private IntegerField integerFieldLabelled(String label) {
        return find(IntegerField.class, view).all().stream()
                                             .filter(field -> label.equals(field.getLabel()))
                                             .findFirst()
                                             .orElseThrow(() -> new AssertionError("No integer field labelled: " + label));
    }

    private Checkbox checkboxLabelled(String label) {
        return find(Checkbox.class, view).all().stream()
                                      .filter(cb -> label.equals(cb.getLabel()))
                                      .findFirst()
                                      .orElseThrow(() -> new AssertionError("No checkbox labelled: " + label));
    }

    @Test
    @DisplayName("The view renders exactly one 'Manage Commands' button")
    void view_rendersCommandsButton() {
        enterWithItemId(null);

        assertThat(commandsButton()).isNotNull();
    }

    @Test
    @DisplayName("The 'Commands' button sits immediately to the right of the 'Is worn' checkbox")
    void commandsButton_sitsRightOfIsWornCheckbox() {
        enterWithItemId(null);

        Button commands = commandsButton();
        Checkbox worn = checkboxLabelled("Is worn");

        Component parent = commands.getParent().orElseThrow();
        assertThat(worn.getParent()).contains(parent);

        List<Component> row = parent.getChildren().toList();
        assertThat(row.indexOf(commands)).isEqualTo(row.indexOf(worn) + 1);
    }

    @Test
    @DisplayName("The 'Commands' button is disabled for a new (unsaved) item")
    void commandsButton_isDisabled_forNewItem() {
        // No itemId entered and nothing in the container -> brand-new item.
        enterWithItemId(null);

        assertThat(commandsButton().isEnabled()).isFalse();
    }

    @Test
    @DisplayName("The 'Commands' button is enabled for an item that exists in the container")
    void commandsButton_isEnabled_forExistingItem() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);

        assertThat(commandsButton().isEnabled()).isTrue();
    }

    @Test
    @DisplayName("The view renders the three item-property checkboxes")
    void view_rendersThreePropertyCheckboxes() {
        enterWithItemId(null);

        assertThat(find(Checkbox.class, view).all())
                .extracting(Checkbox::getLabel)
                .contains("Can be picked up / Is containable", "Is wearable", "Is worn");
    }

    @Test
    @DisplayName("The Save button is disabled immediately after loading data")
    void saveButton_isDisabled_afterSetData() {
        enterWithItemId(null);

        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Toggling a property checkbox marks the form dirty and enables Reset")
    void togglingCheckbox_enablesResetButton() {
        enterWithItemId(null);

        Button reset = find(Button.class, view).withText("Reset").single();
        assertThat(reset.isEnabled()).isFalse();

        test(checkboxLabelled("Is wearable")).click();

        assertThat(reset.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("The view renders a 'Lighting (Lumen)' field, mirroring LocationEditorView")
    void view_rendersLumenField() {
        enterWithItemId(null);

        assertThat(lumenField().getLabel()).isEqualTo("Lighting (Lumen)");
    }

    @Test
    @DisplayName("The Lumen field is pre-populated from an existing item's data")
    void lumenField_isPrePopulated_forExistingItem() {
        existingItem.setLumen(80);
        locationData.getItemContainerData().getItems().add(existingItem);

        enterWithItemId(ITEM_ID);

        assertThat(lumenField().getValue()).isEqualTo(80);
    }

    @Test
    @DisplayName("A new item's Lumen field defaults to no light")
    void lumenField_defaultsToZero_forNewItem() {
        enterWithItemId(null);

        assertThat(lumenField().getValue()).isZero();
    }

    @Test
    @DisplayName("Changing the Lumen field marks the form dirty and enables Reset")
    void changingLumenField_enablesResetButton() {
        enterWithItemId(null);

        Button reset = find(Button.class, view).withText("Reset").single();
        assertThat(reset.isEnabled()).isFalse();

        lumenField().setValue(42);

        assertThat(reset.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("The view renders a 'Weight' field")
    void view_rendersWeightField() {
        enterWithItemId(null);

        assertThat(weightField().getLabel()).isEqualTo("Weight");
    }

    @Test
    @DisplayName("A new item's Weight field defaults to 1")
    void weightField_defaultsToOne_forNewItem() {
        enterWithItemId(null);

        assertThat(weightField().getValue()).isEqualTo(1);
    }

    @Test
    @DisplayName("The Weight field is pre-populated from an existing item's data")
    void weightField_isPrePopulated_forExistingItem() {
        existingItem.setWeight(7);
        locationData.getItemContainerData().getItems().add(existingItem);

        enterWithItemId(ITEM_ID);

        assertThat(weightField().getValue()).isEqualTo(7);
    }

    @Test
    @DisplayName("Changing the Weight field marks the form dirty and enables Reset")
    void changingWeightField_enablesResetButton() {
        enterWithItemId(null);

        Button reset = find(Button.class, view).withText("Reset").single();
        assertThat(reset.isEnabled()).isFalse();

        weightField().setValue(3);

        assertThat(reset.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("A changed weight is saved to the item")
    void changedWeight_isSaved() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);

        weightField().setValue(5);
        test(find(Button.class, view).withText("Save").single()).click();

        verify(adventureService).saveAdventureData(adventureData);
        assertThat(adventureData.getLocationData().get(locationData.getId()).getItemContainerData().getItems())
                .singleElement().satisfies(saved -> assertThat(saved.getWeight()).isEqualTo(5));
    }

    @Test
    @DisplayName("A weight of 0 (weightless) is accepted")
    void zeroWeight_isAccepted() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);

        weightField().setValue(0);

        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Clearing the Weight field or entering a negative weight disables Save")
    void emptyOrNegativeWeight_disablesSave() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);
        Button save = find(Button.class, view).withText("Save").single();

        weightField().setValue(2);
        assertThat(save.isEnabled()).isTrue();

        weightField().setValue(null);
        assertThat(save.isEnabled()).isFalse();

        weightField().setValue(-1);
        assertThat(save.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Clearing the Lumen field or entering a value outside 0..100 disables Save")
    void emptyOrOutOfRangeLumen_disablesSave() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);
        Button save = find(Button.class, view).withText("Save").single();

        lumenField().setValue(50);
        assertThat(save.isEnabled()).isTrue();

        lumenField().setValue(null);
        assertThat(save.isEnabled()).isFalse();

        lumenField().setValue(-1);
        assertThat(save.isEnabled()).isFalse();

        lumenField().setValue(101);
        assertThat(save.isEnabled()).isFalse();

        lumenField().setValue(100);
        assertThat(save.isEnabled()).isTrue();
    }

    @Test
    void resetAfterTickingPickedUp_restoresEverything() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);
        TextArea shortDescription = find(TextArea.class, view).withCaption("Short description").single();
        Checkbox pickedUp = find(Checkbox.class, view).withCaption("Can be picked up / Is containable").single();

        test(shortDescription).setValue("typed text");
        test(pickedUp).click();
        test(find(Button.class, view).withText("Reset").single()).click();

        assertThat(shortDescription.getValue()).isEqualTo("A golden sword");
        assertThat(pickedUp.getValue()).isFalse();
        assertThat(existingItem.getDescriptionData().getShortDescription()).isEqualTo("A golden sword");
        assertThat(existingItem.isContainable()).isFalse();
    }

    @Test
    void savingAnUnplacedItem_keepsItUnplaced() {
        TestSupporter.addUnplaced(adventureData, existingItem);
        enterWithItemId(ITEM_ID);
        assertThat(commandsButton().isEnabled()).isTrue();

        weightField().setValue(5);
        test(find(Button.class, view).withText("Save").single()).click();

        verify(adventureService).saveAdventureData(adventureData);
        assertThat(adventureData.getUnplacedItems().getItems()).containsExactly(existingItem);
        assertThat(existingItem.getWeight()).isEqualTo(5);
        assertThat(existingItem.getLocationId()).isNull();
        assertThat(locationData.getItemContainerData().getItems()).isEmpty();
    }

    @Test
    void startsIn_saysWhereTheItemIs() {
        TestSupporter.addUnplaced(adventureData, existingItem);
        ItemData watch = new ItemData();
        watch.setId("watch");
        adventureData.getPlayerPocket().getItems().add(watch);
        ItemData lamp = new ItemData();
        lamp.setId("lamp");
        locationData.getItemContainerData().getItems().add(lamp);

        assertThat(startsInOf(ITEM_ID)).isEqualTo("Not placed");
        assertThat(startsInOf("watch")).isEqualTo("your pocket");
        assertThat(startsInOf("lamp")).isEqualTo("Test Location");
        assertThat(startsInOf(null)).isEqualTo("Not placed");
    }

    private String startsInOf(String anItemId) {
        enterWithItemId(anItemId);
        assertThat(find(TextField.class, view).all()).extracting(TextField::getLabel).doesNotContain("Location ID");
        TextField startsIn = find(TextField.class, view).withCaption("Starts in").single();
        assertThat(startsIn.isReadOnly()).isTrue();
        return startsIn.getValue();
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the item")
    void aFailedSave_tellsTheAuthor() {
        locationData.getItemContainerData().getItems().add(existingItem);
        enterWithItemId(ITEM_ID);
        doThrow(new IllegalStateException("no connection")).when(adventureService).saveAdventureData(any());

        test(find(TextArea.class, view).withCaption("Short description").single()).setValue("A dull sword");
        test(find(Button.class, view).withText("Save").single()).click();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not save the item: no connection");
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);
        verify(leaving).postpone();
    }
}
