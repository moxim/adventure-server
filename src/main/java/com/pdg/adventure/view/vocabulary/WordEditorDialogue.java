package com.pdg.adventure.view.vocabulary;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.radiobutton.RadioGroupVariant;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.*;

import static com.pdg.adventure.view.support.UiSupporter.BOLD;
import static com.pdg.adventure.view.support.UiSupporter.FONT_WEIGHT;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;

public class WordEditorDialogue {

    private final VocabularyData vocabularyData;
    private final List<GuiListener> guiListeners;
    private final List<SaveListener> saveListeners;
    private RadioButtonGroup<Word.Type> typeSelector;
    private final Binder<Word> binder;

    private ComboBox<Word> synonyms;
    private TextField wordText;
    private Button saveButton;
    private Word currentWord;

    public enum EditType {
        EDIT("Edit"),
        NEW("New");

        private final String value;

        EditType(String aValue) {
            value = aValue;
        }
    }

    private EditType editType = EditType.NEW;

    public WordEditorDialogue(VocabularyData aVocabulary) {
        vocabularyData = aVocabulary;
        binder = new Binder<>(Word.class);
        guiListeners = new ArrayList<>();
        saveListeners = new ArrayList<>();

        createSaveButton();
        createWordField();
        createTypeSelector();
        createSynonymSelector();
    }

    public void addGuiListener(GuiListener aGuiListener) {
        guiListeners.add(aGuiListener);
    }

    public void addSaveListener(SaveListener aSaveListener) {
        saveListeners.add(aSaveListener);
    }

    public void open(EditType anEditType, DescribableWordAdapter aWordWrapper) {
        editType = anEditType;
        switch (anEditType) {
            case EDIT: {
                currentWord = aWordWrapper.word();
                wordText.setValue(currentWord.getText());
                typeSelector.setValue(currentWord.getType());
                Word synonym = currentWord.getSynonym();
                if (synonym != null) {
                    synonyms.setValue(synonym);
                } else {
                    synonyms.clear();
                }
                // Update synonym dropdown to exclude current word
                updateSynonymItems();
                break;
            }
            case NEW: {
                currentWord = new Word("", Word.Type.NOUN);
                wordText.clear();
                typeSelector.setValue(Word.Type.NOUN); // Default to NOUN
                synonyms.clear();
                // Reset synonym dropdown to show all words
                updateSynonymItems();
                break;
            }
        }

        Dialog dialog = new Dialog();
        // STRICT (not the default VISUAL) so Flow marks the background view's components inert
        // while this dialog is open - VISUAL only draws a curtain, it doesn't stop a global
        // Key.ESCAPE click-shortcut elsewhere on the page (e.g. VocabularyMenuView's Back button)
        // from also firing on the same keypress that closes this dialog.
        dialog.setModality(ModalityMode.STRICT);
        dialog.setDraggable(true);
        dialog.getHeader().add(createDialogHeader(anEditType));
        dialog.getFooter().add(createDialogFooter(dialog)); // footer first, or saveButton is null
        dialog.add(createDialogContent());
        dialog.setMinWidth("40%");

        // Handle synonym change to set proper type selector state
        handleSynonymChange();

        // Trigger initial validation
        validateAndUpdateSaveButton();

        dialog.open();
    }


    private Component createDialogContent() {

        HorizontalLayout wordDefinition = new HorizontalLayout();
        wordDefinition.add(wordText, typeSelector);

        VerticalLayout fieldLayout = new VerticalLayout(wordDefinition, synonyms);
        fieldLayout.setSpacing(false);
        fieldLayout.setPadding(false);
        fieldLayout.setAlignItems(FlexComponent.Alignment.STRETCH);
        fieldLayout.getStyle().set("width", "300px").set("max-width", "100%");

        return fieldLayout;
    }

    private void createSynonymSelector() {
        ComboBox.ItemFilter<Word> wordItemFilter = WordFilter.filterByTypeOrText();
        synonyms = new ComboBox<>("Synonyms");
        synonyms.setItems(wordItemFilter, vocabularyData.getWords());
        synonyms.setItemLabelGenerator(Word::getText);
        synonyms.addValueChangeListener(_ -> {
            handleSynonymChange();
            validateAndUpdateSaveButton();
        });
        synonyms.setHelperText("A synonym has precedence over a type.");
        synonyms.setTooltipText("You may filter on a word's type or text.");
    }

    /**
     * Handles changes to the synonym selector.
     * When a synonym is selected, the type selector is disabled since type is inherited.
     */
    private void handleSynonymChange() {
        Word selectedSynonym = synonyms.getValue();
        if (selectedSynonym != null) {
            // Disable type selector and set it to the synonym's type
            typeSelector.setEnabled(false);
            typeSelector.setValue(selectedSynonym.getType());
            typeSelector.setHelperText("Type inherited from synonym: " + selectedSynonym.getText());
        } else {
            // Re-enable type selector
            typeSelector.setEnabled(true);
            typeSelector.setHelperText(null);
            // Set default type if none selected
            if (typeSelector.getValue() == null) {
                typeSelector.setValue(Word.Type.NOUN);
            }
        }
    }

    private void createWordField() {
        wordText = new TextField("Word");
        wordText.setRequired(true);
        wordText.addValueChangeListener(_ -> validateAndUpdateSaveButton());
        wordText.setValueChangeMode(ValueChangeMode.EAGER);
        wordText.focus();
        wordText.setHelperText("Combine with a synonym or a type.");

    }

    private void createTypeSelector() {
        typeSelector = new RadioButtonGroup<>();
        typeSelector.addThemeVariants(RadioGroupVariant.LUMO_HELPER_ABOVE_FIELD);
        typeSelector.getStyle().set("--vaadin-input-field-border-width", "1px");
        typeSelector.setLabel("Type");
        List<Word.Type> typeList = new ArrayList<>();
        Collections.addAll(typeList, Word.Type.values());
        typeSelector.addValueChangeListener(_ -> validateAndUpdateSaveButton());
        typeSelector.setItems(typeList);
        typeSelector.setRenderer(new ComponentRenderer<Component, Word.Type>(wordType -> new Text(wordType.name())));
    }

    /**
     * Validates the form and updates the save button state.
     * Requirements:
     * - Word text must not be empty or whitespace
     * - Either type OR synonym must be selected (mutually exclusive if synonym is selected)
     * - If synonym is selected, it cannot be the current word (in edit mode)
     */
    private void validateAndUpdateSaveButton() {
        boolean isValid = isFormValid();
        saveButton.setEnabled(isValid);
    }

    /**
     * Checks if the form is valid for saving.
     * Package-private for testing.
     */
    boolean isFormValid() {
        // Word text must not be empty
        String text = wordText.getValue();
        if (text == null || text.trim().isEmpty()) {
            return false;
        }

        if (!WordRules.isSingleWord(text)) {
            return false;
        }

        // When synonym is selected, type can be ignored (it will be inherited)
        Word selectedSynonym = synonyms.getValue();
        Word.Type selectedType = typeSelector.getValue();

        // Must have either a synonym or a type
        return selectedSynonym != null || selectedType != null;
    }

    /**
     * Updates the synonym dropdown items, filtering out the current word when in edit mode.
     * Package-private for testing.
     */
    void updateSynonymItems() {
        ComboBox.ItemFilter<Word> wordItemFilter = WordFilter.filterByTypeOrText();

        if (editType == EditType.EDIT && currentWord != null) {
            // Filter out the current word to prevent self-reference
            Collection<Word> availableWords = vocabularyData.getWords().stream()
                                                            .filter(word -> !word.equals(currentWord))
                                                            .toList();
            synonyms.setItems(wordItemFilter, availableWords);
        } else {
            synonyms.setItems(wordItemFilter, vocabularyData.getWords());
        }
    }

    private Component createDialogFooter(Dialog dialog) {
        Button cancelButton = new Button("Cancel", _ -> {
            dialog.close();
            notifyListeners(false);
        });
        cancelButton.addClickShortcut(Key.ESCAPE);

        saveButton.addClickListener(_ -> {
            try {
                if (editType == EditType.EDIT) {
                    saveEditedWord(dialog);
                } else {
                    saveNewWord(dialog);
                }
            } catch (IllegalArgumentException ex) {
                showErrorNotification(ex.getMessage());
            } catch (Exception ex) {
                showErrorNotification("An unexpected error occurred: " + ex.getMessage());
            }
        });

        HorizontalLayout hl = new HorizontalLayout();
        hl.add(cancelButton, saveButton);
        return hl;
    }

    /**
     * Saves a new word to the vocabulary.
     */
    private void saveNewWord(Dialog dialog) {
        String newWordText = wordText.getValue().toLowerCase().trim();

        if (WordRules.isTaken(vocabularyData, newWordText, null)) {
            showDuplicate(newWordText);
            return;
        }

        Word selectedSynonym = synonyms.getValue();
        if (selectedSynonym == null) {
            // Create word with type
            vocabularyData.createWord(newWordText, typeSelector.getValue());
        } else {
            // Create synonym
            vocabularyData.createSynonym(newWordText, selectedSynonym);
        }

        dialog.close();
        notifyListeners(true);
        showSuccessNotification("Word '" + newWordText + "' created successfully");
    }

    /**
     * Saves an edited word to the vocabulary.
     */
    private void saveEditedWord(Dialog dialog) {
        String newWordText = wordText.getValue().toLowerCase().trim();

        if (WordRules.isTaken(vocabularyData, newWordText, currentWord)) {
            showDuplicate(newWordText);
            return;
        }

        Word desiredSynonym = synonyms.getValue();
        Word.Type desiredType = typeSelector.getValue();
        Optional<String> problem = WordRules.problemWith(currentWord, newWordText, desiredSynonym, desiredType);
        if (problem.isPresent()) {
            showErrorNotification(problem.get());
            return;
        }

        // When the word becomes a synonym, words that point at it would form a two-level chain:
        // ask first whether to point them directly at the new root. Nothing changes until then.
        List<Word> affectedWords = WordRules.wordsToRepoint(vocabularyData, currentWord, desiredSynonym);
        Runnable applyEdit = () -> WordRules.apply(vocabularyData, currentWord, newWordText, desiredSynonym,
                                                   desiredType);
        if (!affectedWords.isEmpty()) {
            showSynonymCascadeDialog(dialog, newWordText, WordRules.rootOf(desiredSynonym), affectedWords, applyEdit);
            return;
        }

        applyEdit.run();
        dialog.close();
        notifyListeners(true);
        showSuccessNotification("Word updated successfully");
    }

    private void showDuplicate(final String newWordText) {
        wordText.setErrorMessage(VocabularyData.DUPLICATE_WORD_TEXT.formatted(newWordText));
        wordText.setInvalid(true);
    }

    private void showSynonymCascadeDialog(Dialog parentDialog, String editedText, Word newRoot,
                                           List<Word> affectedWords, Runnable applyEdit) {
        Dialog cascadeDialog = new Dialog();
        // Same STRICT-modality fix as the parent dialog (see open()) - otherwise a stray ESC
        // here (which deliberately does nothing to this dialog, per setCloseOnEsc(false) below)
        // would still fire VocabularyMenuView's background Back-button shortcut.
        cascadeDialog.setModality(ModalityMode.STRICT);
        cascadeDialog.setDraggable(true);
        cascadeDialog.setCloseOnEsc(false);
        cascadeDialog.setCloseOnOutsideClick(false);
        cascadeDialog.setMinWidth("40%");

        H2 header = new H2("Update Synonym References");
        header.addClassName("draggable");
        header.getStyle().set("margin", "0").set("font-size", "1.5em")
              .set(FONT_WEIGHT, BOLD).set("cursor", "move")
              .set("padding", "var(--lumo-space-m) 0").set("flex", "1");
        cascadeDialog.getHeader().add(header);

        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.setSpacing(true);

        content.add(new Paragraph(affectedWords.size() + " word(s) used '"
                + editedText + "' as their synonym. Since '"
                + editedText + "' is now a synonym of '"
                + newRoot.getText() + "', they should point directly to '"
                + newRoot.getText() + "':"));

        VerticalLayout wordList = new VerticalLayout();
        wordList.getStyle().set("margin-left", "var(--lumo-space-m)");
        wordList.setPadding(false);
        wordList.setSpacing(false);
        for (Word w : affectedWords) {
            wordList.add(new Span("• " + w.getText() + " (" + w.getType() + ")"));
        }
        content.add(wordList);

        Span warning = new Span("⚠ Warning: Synonyms inherit the type of their root word."
                + " Updating will assign these words the type of '"
                + newRoot.getText() + "' (" + newRoot.getType() + ").");
        warning.getStyle()
               .set("color", "var(--lumo-warning-text-color)")
               .set(FONT_WEIGHT, BOLD)
               .set("display", "block");
        content.add(warning);

        content.add(new Paragraph("Update these words to point directly to '"
                + newRoot.getText() + "'?"));

        cascadeDialog.add(content);

        Button updateButton = new Button("Update All", _ -> {
            if (!applied(applyEdit)) {
                return;
            }
            WordRules.pointTo(affectedWords, newRoot);
            cascadeDialog.close();
            parentDialog.close();
            notifyListeners(true);
            showSuccessNotification("Word and " + affectedWords.size()
                    + " synonym reference(s) updated successfully");
        });
        updateButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button skipButton = new Button("Skip", _ -> {
            if (!applied(applyEdit)) {
                return;
            }
            cascadeDialog.close();
            parentDialog.close();
            notifyListeners(true);
            showSuccessNotification("Word updated successfully");
        });

        // Cancel backs out of the save: nothing has changed yet, and the word dialog stays open.
        Button cancelButton = new Button("Cancel", _ -> cascadeDialog.close());

        cascadeDialog.getFooter().add(new HorizontalLayout(cancelButton, skipButton, updateButton));

        cascadeDialog.open();
    }

    /** Runs the edit; if the word has gone from the vocabulary meanwhile, says so and returns false. */
    private boolean applied(Runnable anEdit) {
        try {
            anEdit.run();
            return true;
        } catch (IllegalArgumentException ex) {
            showErrorNotification(ex.getMessage());
            return false;
        }
    }

    /**
     * Shows a success notification to the user.
     */
    private void showSuccessNotification(String message) {
        Notification notification = Notification.show(message, 2000, Notification.Position.BOTTOM_START);
        notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
    }

    /**
     * Shows an error notification to the user.
     */
    private void showErrorNotification(String message) {
        Notification notification = Notification.show(message, 5000, Notification.Position.MIDDLE);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }

    private void createSaveButton() {
        saveButton = new Button("Save");
        saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveButton.setEnabled(false);
        saveButton.addClickShortcut(Key.ENTER);
    }

    private void notifyListeners(boolean aFlagWhetherTheyShouldSaveAndUpdateTheirGUI) {
        if (aFlagWhetherTheyShouldSaveAndUpdateTheirGUI) {
            for (GuiListener guiListener : guiListeners) {
                guiListener.updateGui();
            }
            for (SaveListener saveListener : saveListeners) {
                saveListener.persistData();
            }
        }
    }

    private Component createDialogHeader(EditType anEditType) {
        H2 header = new H2(anEditType.value + " word");
        header.addClassName("draggable");
        header.getStyle().set("margin", "0").set("font-size", "1.5em")
              .set(FONT_WEIGHT, BOLD).set("cursor", "move")
              .set("padding", "var(--lumo-space-m) 0").set("flex", "1");

        return header;
    }

}
