package com.pdg.adventure.view.adventure;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ExecutedJavaScript;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.RouteParam;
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
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.support.ViewHints;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.RouteIds;

class AdventureEditorViewRoutingTest extends BrowserlessTest {

    private AdventureAccessService accessService;
    private AdventureEditorView view;

    @BeforeEach
    void setUp() {
        accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));
        view = new AdventureEditorView(accessService);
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
    void beforeEnter_validAdventureId_setsTitleFromAdventureTitle() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setTitle("The Demo");
        adventure.setLocationData(new HashMap<>());
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        assertThat(view.getPageTitle()).isEqualTo("Edit Adventure: The Demo");
    }

    @Test
    void totalItems_countsThoseInThePocketAndNotPlaced() {
        VocabularyData vocabulary = new VocabularyData();
        AdventureData adventure = TestSupporter.createAdventure("adv-1", vocabulary,
                TestSupporter.createLocation("hall", TestSupporter.createItem("sword", "sword", vocabulary)));
        adventure.getPlayerPocket().getItems().add(TestSupporter.createItem("lamp", "lamp", vocabulary));
        TestSupporter.addUnplaced(adventure, TestSupporter.createItem("ghost", "ghost", vocabulary));
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        assertThat(find(TextField.class, view).withCaption("Total Items").single().getValue()).isEqualTo("3");
    }

    @Test
    void beforeEnter_unknownAdventureId_forwardsToAdventuresMenuInsteadOfCrashing() {
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class)))
                .thenReturn(Optional.empty());
        BeforeEnterEvent event = eventWithAdventureId("missing");

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).isEqualTo("Adventure not found or access denied: missing");
    }

    @Test
    void beforeEnter_noAdventureId_setsNewAdventureTitle() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters());

        view.beforeEnter(event);

        assertThat(view.getPageTitle()).isEqualTo("A new adventure awaits!");
    }

    @Test
    void beforeEnter_newAdventure_disablesTestButton() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters());

        view.beforeEnter(event);

        assertThat(find(Button.class, view).withText("Test").single().isEnabled()).isFalse();
    }

    @Test
    void beforeEnter_savedAdventureWithLocations_enablesTestButton() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        assertThat(find(Button.class, view).withText("Test").single().isEnabled()).isTrue();
    }

    @Test
    void beforeEnter_adventureWithNoLocations_disablesTestButton() {
        AdventureData adventure = new AdventureData();
        adventure.setId("adv-empty");
        adventure.setTitle("Empty");
        adventure.setLocationData(new HashMap<>());
        when(accessService.findEditableAdventureById(eq("adv-empty"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-empty"));

        assertThat(find(Button.class, view).withText("Test").single().isEnabled()).isFalse();
    }

    @Test
    void beforeEnter_adventureWithLocationsButNoStartLocation_disablesTestButtonAndSaysWhy() {
        AdventureData adventure = adventureWithOneLocation("adv-1", "The Demo");
        adventure.setCurrentLocationId("");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        Button testButton = find(Button.class, view).withText("Test").single();
        assertThat(testButton.isEnabled()).isFalse();
        assertThat(testButton.getTooltip().getText()).isEqualTo(ViewHints.NO_START_LOCATION_TEXT);
    }

    @Test
    void editingTheTitle_disablesTestButton_untilSaved() {
        AdventureData adventure = adventureWithOneLocation("adv-1", "The Demo");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithAdventureId("adv-1"));
        Button testButton = find(Button.class, view).withText("Test").single();
        assertThat(testButton.isEnabled()).isTrue();

        TextField titleField = find(TextField.class, view).withLabel("Title").single();
        test(titleField).setValue("A New Title");
        assertThat(testButton.isEnabled())
                .as("unsaved changes must disable Test, which only ever plays the saved adventure")
                .isFalse();

        Button saveButton = find(Button.class, view).withText("Save").single();
        test(saveButton).click();

        assertThat(testButton.isEnabled())
                .as("saving should rebase Binder.hasChanges() so Test re-enables")
                .isTrue();
        verify(accessService).saveAdventureData(eq(adventure), any(UserData.class));
    }

    @Test
    void subWorkflowsButton_followsTheResponsesButton() {
        Button responses = find(Button.class, view).withText("Responses").single();
        Button subWorkflows = find(Button.class, view).withText("Sub-workflows").single();

        Component menu = responses.getParent().orElseThrow();

        assertThat(subWorkflows.getParent()).contains(menu);
        assertThat(menu.getElement().indexOfChild(subWorkflows.getElement()))
                .isEqualTo(menu.getElement().indexOfChild(responses.getElement()) + 1);
    }

    @Test
    void openingAnAdventure_leavesSaveDisabled() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));

        view.beforeEnter(eventWithAdventureId("adv-1"));

        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isFalse();
    }

    @Test
    void leavingWithAnUnsavedTitle_asks() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));
        view.beforeEnter(eventWithAdventureId("adv-1"));

        test(find(TextField.class, view).withLabel("Title").single()).setValue("A New Title");
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);

        verify(leaving).postpone();
    }

    @Test
    void aMenuButton_withUnsavedChanges_asksBeforeLeaving() {
        AdventureData adventure = adventureWithOneLocation("adv-1", "The Demo");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithAdventureId("adv-1"));

        test(find(TextField.class, view).withLabel("Title").single()).setValue("A New Title");
        test(find(Button.class, view).withText("Locations").single()).click();
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);

        verify(leaving).postpone();
        assertThat(adventure.getTitle()).isEqualTo("The Demo");
    }

    @Test
    void anEmptyTitle_keepsSaveDisabledAndSaysWhy() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));
        view.beforeEnter(eventWithAdventureId("adv-1"));

        TextField titleField = find(TextField.class, view).withLabel("Title").single();
        test(titleField).setValue("");

        assertThat(find(Button.class, view).withText("Save").single().isEnabled()).isFalse();
        assertThat(titleField.isInvalid()).isTrue();
        assertThat(titleField.getErrorMessage()).isEqualTo("You must provide a title.");
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the adventure")
    void aFailedSave_tellsTheAuthorAndKeepsTestDisabled() {
        AdventureData adventure = adventureWithOneLocation("adv-1", "The Demo");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));
        view.beforeEnter(eventWithAdventureId("adv-1"));
        doThrow(new IllegalStateException("no connection"))
                .when(accessService).saveAdventureData(any(AdventureData.class), any(UserData.class));

        test(find(TextField.class, view).withLabel("Title").single()).setValue("A New Title");
        test(find(Button.class, view).withText("Save").single()).click();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not save the adventure: no connection");
        assertThat(find(Button.class, view).withText("Test").single().isEnabled()).isFalse();
        BeforeLeaveEvent leaving = mock(BeforeLeaveEvent.class);
        view.beforeLeave(leaving);
        verify(leaving).postpone();
    }

    @Test
    void escape_leavesOnce() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));
        view.beforeEnter(eventWithAdventureId("adv-1"));
        ExecutedJavaScript sentByEscape = ExecutedJavaScript.capture();

        fireShortcut(Key.ESCAPE);

        assertThat(sentByEscape.getExecutions())
                .filteredOn(execution -> execution.getExpression().contains("stepBackTo"))
                .hasSize(1);
    }

    private static AdventureData adventureWithOneLocation(String anAdventureId, String aTitle) {
        AdventureData adventure = new AdventureData();
        adventure.setId(anAdventureId);
        adventure.setTitle(aTitle);
        HashMap<String, LocationData> locations = new HashMap<>();
        LocationData location = new LocationData();
        location.setId("loc-1");
        location.getDescriptionData().setNoun(new Word("hall", Word.Type.NOUN));
        locations.put("loc-1", location);
        adventure.setLocationData(locations);
        adventure.setCurrentLocationId("loc-1");
        return adventure;
    }

    private static final List<String> MENUS = List.of(
            "Vocabulary", "Messages", "System Messages", "Locations", "Items", "Pictures", "Sounds", "Variables",
            "Workflow I", "Workflow II", "Responses", "Sub-workflows");

    private void assertMenusEnabled(boolean isEnabled) {
        assertThat(MENUS).allSatisfy(
                menu -> assertThat(find(Button.class, view).withText(menu).single().isEnabled()).isEqualTo(isEnabled));
    }

    private void enterNewAdventure() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new RouteParameters());
        view.beforeEnter(event);
    }

    @Test
    void theMenusOfANewAdventure_waitForItsFirstSave() {
        enterNewAdventure();
        assertMenusEnabled(false);

        test(find(TextField.class, view).withLabel("Title").single()).setValue("The Demo");
        assertMenusEnabled(false);
        test(find(Button.class, view).withText("Save").single()).click();

        assertMenusEnabled(true);
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the adventure")
    void theMenusOfANewAdventure_stayOffWhenItsFirstSaveFails() {
        doThrow(new IllegalStateException("no connection")).when(accessService).createAdventure(any(), any());
        enterNewAdventure();

        test(find(TextField.class, view).withLabel("Title").single()).setValue("The Demo");
        test(find(Button.class, view).withText("Save").single()).click();

        assertMenusEnabled(false);
    }

    @Test
    void theMenusOfASavedAdventure_stayOnWithUnsavedChanges() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureWithOneLocation("adv-1", "The Demo")));
        view.beforeEnter(eventWithAdventureId("adv-1"));
        assertMenusEnabled(true);

        test(find(TextField.class, view).withLabel("Title").single()).setValue("Another title");

        assertMenusEnabled(true);
    }
}
