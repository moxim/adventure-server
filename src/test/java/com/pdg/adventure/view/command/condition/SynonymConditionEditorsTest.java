package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.combobox.ComboBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;

/** A condition whose word has become a synonym since still shows that word, and can be saved as it is. */
class SynonymConditionEditorsTest {

    private AdventureData adventureData;
    private VocabularyData vocabulary;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        vocabulary = adventureData.getVocabularyData();
    }

    @ParameterizedTest
    @EnumSource(value = Word.Type.class, names = {"NOUN", "ADJECTIVE", "PREPOSITION", "ADVERB"})
    void theStoredWord_isShownAndOffered_thoughItIsASynonymNow(Word.Type aType) {
        Word root = vocabulary.createWord("root", aType);
        Word stored = vocabulary.createSynonym("stored", root);
        Word other = vocabulary.createSynonym("other", root);

        AbstractSingleWordConditionEditor<?> editor = editorFor(aType, "stored");
        editor.initialize();

        assertThat(editor.validate()).isTrue();
        assertThat(editor.getConditionSummary()).isEqualTo("stored");
        assertThat(editor.currentWordText()).isEqualTo("stored");
        assertThat(words(editor)).contains(root, stored).doesNotContain(other);
    }

    @SuppressWarnings("unchecked")
    private static List<Word> words(AbstractSingleWordConditionEditor<?> anEditor) {
        return anEditor.getChildren().filter(ComboBox.class::isInstance).map(child -> (ComboBox<Word>) child)
                       .findFirst().orElseThrow().getListDataView().getItems().toList();
    }

    private AbstractSingleWordConditionEditor<?> editorFor(Word.Type aType, String aText) {
        return switch (aType) {
            case NOUN -> {
                Noun2ConditionData data = new Noun2ConditionData();
                data.setNoun2Text(aText);
                yield new Noun2ConditionEditor(data, adventureData);
            }
            case ADJECTIVE -> {
                Adjective2ConditionData data = new Adjective2ConditionData();
                data.setAdjective2Text(aText);
                yield new Adjective2ConditionEditor(data, adventureData);
            }
            case PREPOSITION -> {
                PrepositionConditionData data = new PrepositionConditionData();
                data.setPrepositionText(aText);
                yield new PrepositionConditionEditor(data, adventureData);
            }
            case ADVERB -> {
                AdverbConditionData data = new AdverbConditionData();
                data.setAdverbText(aText);
                yield new AdverbConditionEditor(data, adventureData);
            }
            default -> throw new IllegalArgumentException("No condition for " + aType);
        };
    }
}
