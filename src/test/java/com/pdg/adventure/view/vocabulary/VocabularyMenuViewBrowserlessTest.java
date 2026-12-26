package com.pdg.adventure.view.vocabulary;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;

/**
 * Covers VocabularyMenuView interactions not already exercised by VocabularyMenuViewTest
 * (plain construction/beforeEnter) or VocabularyMenuViewRoutingTest (Create Word, routing).
 * Context-menu (Edit/Show Usages/Delete) flows are left uncovered here: there's no established
 * pattern in this codebase for driving a GridContextMenu item click in browserless tests, and
 * WordUsageTrackerTest already covers the usage-lookup logic those menu items delegate to.
 */
class VocabularyMenuViewBrowserlessTest extends BrowserlessTest {

    private AdventureService adventureService;
    private AdventureAccessService accessService;
    private VocabularyMenuView view;
    private AdventureData adventureData;
    private VocabularyData vocabularyData;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        accessService = mock(AdventureAccessService.class);

        vocabularyData = new VocabularyData();
        adventureData = new AdventureData();
        adventureData.setId("adv-1");
        adventureData.setVocabularyData(vocabularyData);

        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        view = new VocabularyMenuView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void enterWithAdventure() {
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        var event = mock(com.vaadin.flow.router.BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(new com.vaadin.flow.router.RouteParameters(
                new com.vaadin.flow.router.RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
        view.beforeEnter(event);
    }

    @Test
    @DisplayName("Selecting a grid row enables the Edit Word button; clearing the selection disables it again")
    void selectingAGridRow_enablesEditButton() {
        vocabularyData.addWord(new Word("sword", Word.Type.NOUN));
        enterWithAdventure();

        Button editButton = find(Button.class, view).withText("Edit Word").single();
        assertThat(editButton.isEnabled()).isFalse();

        Grid<?> grid = find(Grid.class, view).single();
        test(grid).select(0);
        assertThat(editButton.isEnabled()).isTrue();

        grid.deselectAll();
        assertThat(editButton.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Double-clicking a grid row opens the word editor dialog pre-filled with that word")
    void doubleClickingAGridRow_opensEditDialogForThatWord() {
        vocabularyData.addWord(new Word("sword", Word.Type.NOUN));
        enterWithAdventure();

        Grid<?> grid = find(Grid.class, view).single();
        test(grid).doubleClickRow(0);

        Dialog dialog = find(Dialog.class).single();
        assertThat(find(TextField.class, dialog).single().getValue()).isEqualTo("sword");
    }

    @Test
    @DisplayName("A new word is saved with the word dialog; the view itself has no Save button")
    void creatingAWord_savesTheAdventureWithoutASaveButtonInTheView() {
        enterWithAdventure();
        assertThat(find(Button.class, view).withText("Save").all()).isEmpty();

        test(find(Button.class, view).withText("Create Word").single()).click();
        Dialog dialog = find(Dialog.class).single();
        find(TextField.class, dialog).single().setValue("sword");
        find(RadioButtonGroup.class, dialog).single().setValue(Word.Type.NOUN);
        test(find(Button.class, dialog).withText("Save").single()).click();

        assertThat(vocabularyData.findWord("sword")).isPresent();
        verify(adventureService).saveAdventureData(adventureData);
    }

    @Test
    @DisplayName("Typing in the search field filters the grid down to matching words")
    void typingInSearchField_filtersGrid() {
        vocabularyData.addWord(new Word("sword", Word.Type.NOUN));
        vocabularyData.addWord(new Word("shield", Word.Type.NOUN));
        vocabularyData.addWord(new Word("golden", Word.Type.ADJECTIVE));
        enterWithAdventure();

        Grid<?> grid = find(Grid.class, view).single();
        assertThat(test(grid).size()).isEqualTo(3);

        TextField searchField = find(TextField.class, view).single();
        searchField.setValue("sh");

        assertThat(test(grid).size()).isEqualTo(1);
    }

    @Test
    @DisplayName("Deleting a word saves the vocabulary without it before the word itself is deleted")
    void confirmingDelete_savesTheAdventureBeforeItDeletesTheWord() {
        Word sword = new Word("sword", Word.Type.NOUN);
        vocabularyData.addWord(sword);
        enterWithAdventure();

        ConfirmDialog dialog = view.getConfirmDialog(new DescribableWordAdapter(sword), wordGrid(), sword);
        UI.getCurrent().add(dialog);
        dialog.open();
        test(dialog).confirm();

        // the other way round, a failing save would leave a vocabulary that refers to a missing word
        assertThat(vocabularyData.getWords()).isEmpty();
        InOrder order = inOrder(adventureService);
        order.verify(adventureService).saveAdventureData(adventureData);
        order.verify(adventureService).deleteWord(sword);
    }

    @Test
    @DisplayName("Deleting the selected word disables Edit Word")
    void deletingTheSelectedWord_disablesEditWord() {
        Word sword = new Word("sword", Word.Type.NOUN);
        vocabularyData.addWord(sword);
        enterWithAdventure();
        test(wordGrid()).select(0);
        assertThat(editWordButton().isEnabled()).isTrue();

        ConfirmDialog dialog = view.getConfirmDialog(new DescribableWordAdapter(sword), wordGrid(), sword);
        UI.getCurrent().add(dialog);
        dialog.open();
        test(dialog).confirm();

        assertThat(wordGrid().getListDataView().getItems()).isEmpty();
        assertThat(wordGrid().getSelectedItems()).isEmpty();
        assertThat(editWordButton().isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Rebuilding the grid drops the selection, so Edit Word is disabled with it")
    void updatingTheGrid_disablesEditWord() {
        vocabularyData.addWord(new Word("sword", Word.Type.NOUN));
        enterWithAdventure();
        test(wordGrid()).select(0);

        view.updateGui();

        assertThat(wordGrid().getSelectedItems()).isEmpty();
        assertThat(editWordButton().isEnabled()).isFalse();
    }

    @SuppressWarnings("unchecked")
    private Grid<DescribableWordAdapter> wordGrid() {
        return (Grid<DescribableWordAdapter>) find(Grid.class, view).single();
    }

    private Button editWordButton() {
        return find(Button.class, view).withText("Edit Word").single();
    }
}
