package com.pdg.adventure.view.vocabulary;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;

/**
 * Browserless (UI-unit) tests for WordEditorDialogue, covering the save/cancel flows and
 * dialog wiring that the plain-JUnit WordEditorDialogueTest can't exercise without a UI
 * (Dialog.open() needs a current UI), including the synonym cascade dialog (Cancel, Skip,
 * Update All). The rules themselves (circular synonyms, the wildcard noun) are tested in
 * WordRulesTest.
 */
class WordEditorDialogueBrowserlessTest extends BrowserlessTest {

    private VocabularyData vocabularyData;
    private WordEditorDialogue dialogue;
    private GuiListener guiListener;
    private SaveListener saveListener;

    @BeforeEach
    void setUp() {
        vocabularyData = new VocabularyData();
        dialogue = new WordEditorDialogue(vocabularyData);
        guiListener = mock(GuiListener.class);
        saveListener = mock(SaveListener.class);
        dialogue.addGuiListener(guiListener);
        dialogue.addSaveListener(saveListener);
    }

    @Test
    @DisplayName("open(NEW) shows an empty word field, defaults to Noun, and titles the dialog 'New word'")
    void open_newMode_opensDialogWithEmptyWordFieldAndNounDefault() {
        dialogue.open(WordEditorDialogue.EditType.NEW, null);

        Dialog dialog = find(Dialog.class).single();
        assertThat(find(TextField.class, dialog).single().getValue()).isEmpty();
        assertThat(find(RadioButtonGroup.class, dialog).single().getValue()).isEqualTo(Word.Type.NOUN);
        assertThat(find(H2.class, dialog).single().getText()).isEqualTo("New word");
    }

    @Test
    @DisplayName("open(EDIT) pre-fills the word field with the existing word's text and titles the dialog 'Edit word'")
    void open_editMode_populatesWordTextWithExistingWord() {
        Word sword = vocabularyData.createWord("sword", Word.Type.NOUN);

        dialogue.open(WordEditorDialogue.EditType.EDIT, new DescribableWordAdapter(sword));

        Dialog dialog = find(Dialog.class).single();
        assertThat(find(TextField.class, dialog).single().getValue()).isEqualTo("sword");
        assertThat(find(H2.class, dialog).single().getText()).isEqualTo("Edit word");
    }

    @Test
    @DisplayName("Saving a valid new word creates it, closes the dialog, and notifies both listeners")
    void savingValidNewWord_createsWordClosesDialogAndNotifiesListeners() {
        dialogue.open(WordEditorDialogue.EditType.NEW, null);
        Dialog dialog = find(Dialog.class).single();
        find(TextField.class, dialog).single().setValue("torch");

        test(find(Button.class, dialog).withText("Save").single()).click();

        assertThat(vocabularyData.findWord("torch")).isPresent();
        assertThat(vocabularyData.findWord("torch").get().getType()).isEqualTo(Word.Type.NOUN);
        assertThat(find(Dialog.class).all()).as("dialog closes after a successful save").isEmpty();
        verify(guiListener).updateGui();
        verify(saveListener).persistData();
    }

    @Test
    @DisplayName("Saving a word whose text already exists shows an error and keeps the dialog open")
    void savingDuplicateWordText_showsErrorAndKeepsDialogOpen() {
        vocabularyData.createWord("torch", Word.Type.NOUN);

        dialogue.open(WordEditorDialogue.EditType.NEW, null);
        Dialog dialog = find(Dialog.class).single();
        TextField wordText = find(TextField.class, dialog).single();
        wordText.setValue("torch");

        test(find(Button.class, dialog).withText("Save").single()).click();

        assertThat(find(Dialog.class).all()).as("dialog stays open after a rejected save").hasSize(1);
        assertThat(wordText.isInvalid()).isTrue();
        assertThat(vocabularyData.getWords()).hasSize(1);
        verify(guiListener, never()).updateGui();
        verify(saveListener, never()).persistData();
    }

    @Test
    @DisplayName("Cancel closes the dialog without creating the word or notifying listeners")
    void clickingCancel_closesDialogWithoutSavingOrNotifying() {
        dialogue.open(WordEditorDialogue.EditType.NEW, null);
        Dialog dialog = find(Dialog.class).single();
        find(TextField.class, dialog).single().setValue("torch");

        test(find(Button.class, dialog).withText("Cancel").single()).click();

        assertThat(find(Dialog.class).all()).isEmpty();
        assertThat(vocabularyData.findWord("torch")).isEmpty();
        verify(guiListener, never()).updateGui();
        verify(saveListener, never()).persistData();
    }

    @Test
    @DisplayName("Editing a word's text renames it in place, preserving its type")
    void editingWord_changingTextOnly_updatesWordInPlace() {
        Word typo = vocabularyData.createWord("atack", Word.Type.VERB);

        dialogue.open(WordEditorDialogue.EditType.EDIT, new DescribableWordAdapter(typo));
        Dialog dialog = find(Dialog.class).single();
        find(TextField.class, dialog).single().setValue("attack");

        test(find(Button.class, dialog).withText("Save").single()).click();

        assertThat(vocabularyData.findWord("atack")).isEmpty();
        assertThat(vocabularyData.findWord("attack")).isPresent();
        assertThat(vocabularyData.findWord("attack").get().getType()).isEqualTo(Word.Type.VERB);
        assertThat(find(Dialog.class).all()).isEmpty();
        verify(guiListener).updateGui();
        verify(saveListener).persistData();
    }

    @Test
    @DisplayName("Renaming a word to another existing word's text is rejected, leaving both words untouched")
    void editingWord_renamingToAnotherExistingWordsText_showsErrorAndDoesNotOverwrite() {
        vocabularyData.createWord("sword", Word.Type.NOUN);
        Word blade = vocabularyData.createWord("blade", Word.Type.NOUN);

        dialogue.open(WordEditorDialogue.EditType.EDIT, new DescribableWordAdapter(blade));
        Dialog dialog = find(Dialog.class).single();
        find(TextField.class, dialog).single().setValue("sword");

        test(find(Button.class, dialog).withText("Save").single()).click();

        assertThat(find(Dialog.class).all()).as("dialog stays open after a rejected save").hasSize(1);
        assertThat(vocabularyData.findWord("sword")).isPresent();
        assertThat(vocabularyData.findWord("blade")).isPresent();
        verify(guiListener, never()).updateGui();
        verify(saveListener, never()).persistData();
    }

    @Test
    @DisplayName("Cancel on the reference update changes nothing and goes back to the word dialog")
    void cancellingTheReferenceUpdate_changesNothingAndKeepsTheWordDialogOpen() {
        Word take = vocabularyData.createWord("take", Word.Type.VERB);
        Word grab = vocabularyData.createWord("grab", Word.Type.VERB);
        Word snatch = vocabularyData.createSynonym("snatch", grab);

        Dialog cascade = saveGrabAsSynonymOf(grab, take);
        test(find(Button.class, cascade).withText("Cancel").single()).click();

        assertThat(find(Dialog.class).all()).as("only the word dialog stays open").hasSize(1);
        assertThat(find(H2.class, find(Dialog.class).single()).single().getText()).isEqualTo("Edit word");
        assertThat(grab.getSynonym()).isNull();
        assertThat(snatch.getSynonym()).isSameAs(grab);
        assertThat(vocabularyData.findWord("grab")).containsSame(grab);
        verify(guiListener, never()).updateGui();
        verify(saveListener, never()).persistData();
    }

    @Test
    @DisplayName("Skip on the reference update saves the word and leaves its synonyms pointing at it")
    void skippingTheReferenceUpdate_savesTheWordOnly() {
        Word take = vocabularyData.createWord("take", Word.Type.VERB);
        Word grab = vocabularyData.createWord("grab", Word.Type.VERB);
        Word snatch = vocabularyData.createSynonym("snatch", grab);

        Dialog cascade = saveGrabAsSynonymOf(grab, take);
        test(find(Button.class, cascade).withText("Skip").single()).click();

        assertThat(find(Dialog.class).all()).isEmpty();
        assertThat(grab.getSynonym()).isSameAs(take);
        assertThat(snatch.getSynonym()).isSameAs(grab);
        verify(guiListener).updateGui();
        verify(saveListener).persistData();
    }

    @Test
    @DisplayName("Update All on the reference update saves the word and points its synonyms at the new root")
    void updatingAllReferences_pointsTheSynonymsAtTheNewRoot() {
        Word take = vocabularyData.createWord("take", Word.Type.VERB);
        Word grab = vocabularyData.createWord("grab", Word.Type.VERB);
        Word snatch = vocabularyData.createSynonym("snatch", grab);

        Dialog cascade = saveGrabAsSynonymOf(grab, take);
        test(find(Button.class, cascade).withText("Update All").single()).click();

        assertThat(find(Dialog.class).all()).isEmpty();
        assertThat(grab.getSynonym()).isSameAs(take);
        assertThat(snatch.getSynonym()).isSameAs(take);
        verify(guiListener).updateGui();
        verify(saveListener).persistData();
    }

    @SuppressWarnings("unchecked")
    private Dialog saveGrabAsSynonymOf(Word aGrab, Word aTake) {
        dialogue.open(WordEditorDialogue.EditType.EDIT, new DescribableWordAdapter(aGrab));
        Dialog wordDialog = find(Dialog.class).single();
        ((ComboBox<Word>) find(ComboBox.class, wordDialog).single()).setValue(aTake);
        test(find(Button.class, wordDialog).withText("Save").single()).click();

        List<Dialog> dialogs = find(Dialog.class).all();
        assertThat(dialogs).as("the reference update opens over the word dialog").hasSize(2);
        // Flow attaches a dialog opened over a modal one inside it, so find it from its own button.
        Component component = find(Button.class).withText("Update All").single();
        while (!(component instanceof Dialog)) {
            component = component.getParent().orElseThrow();
        }
        return (Dialog) component;
    }
}
