package com.pdg.adventure.view.vocabulary;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;

class WordRulesTest {

    @ParameterizedTest(name = "\"{0}\" is a single word: {1}")
    @CsvSource(delimiter = '|', value = {
            "sword|true", "Schlüssel|true", "' lamp '|true",
            "''|false", "50%|false", "two words|false", "a1|false", "it's|false"})
    void isSingleWord_acceptsLettersOnly(String aText, boolean anExpectation) {
        assertThat(WordRules.isSingleWord(aText)).isEqualTo(anExpectation);
    }

    @Test
    void isSingleWord_rejectsNull() {
        assertThat(WordRules.isSingleWord(null)).isFalse();
    }

    @Test
    void aWordMayKeepItsOwnText() {
        VocabularyData vocabulary = new VocabularyData();
        Word sword = vocabulary.createWord("sword", Word.Type.NOUN);
        vocabulary.createWord("lamp", Word.Type.NOUN);

        assertThat(WordRules.isTaken(vocabulary, "sword", sword)).isFalse();
        assertThat(WordRules.isTaken(vocabulary, "Sword", sword)).isFalse();
        assertThat(WordRules.isTaken(vocabulary, "lamp", sword)).isTrue();
        assertThat(WordRules.isTaken(vocabulary, "lamp", null)).isTrue();
        assertThat(WordRules.isTaken(vocabulary, "torch", null)).isFalse();
    }

    @Test
    void isCircular_detectsADirectCircle() {
        Word attack = new Word("attack", Word.Type.VERB);
        Word strike = new Word("strike", Word.Type.VERB);
        strike.setSynonym(attack);

        assertThat(WordRules.isCircular(attack, strike)).isTrue();
    }

    @Test
    void isCircular_detectsADeepCircle() {
        Word a = new Word("attack", Word.Type.VERB);
        Word b = new Word("strike", Word.Type.VERB);
        Word c = new Word("hit", Word.Type.VERB);
        b.setSynonym(a);
        c.setSynonym(b);

        assertThat(WordRules.isCircular(a, c)).isTrue();
    }

    @Test
    void isCircular_allowsAChainWithoutACircle() {
        Word a = new Word("attack", Word.Type.VERB);
        Word b = new Word("strike", Word.Type.VERB);
        Word c = new Word("hit", Word.Type.VERB);
        Word d = new Word("smite", Word.Type.VERB);
        b.setSynonym(a);
        c.setSynonym(b);

        assertThat(WordRules.isCircular(d, c)).isFalse();
    }

    @Test
    void theWildcardNoun_mustStayWhatItIs() {
        VocabularyData vocabulary = new VocabularyData();
        Word wildcard = vocabulary.ensureWildcardNoun();
        Word lamp = vocabulary.createWord("lamp", Word.Type.NOUN);
        String expected = "'~' is the wildcard noun for responses and must stay a noun of its own";

        assertThat(WordRules.problemWith(wildcard, "~", null, Word.Type.NOUN)).isEmpty();
        assertThat(WordRules.problemWith(wildcard, "joker", null, Word.Type.NOUN)).contains(expected);
        assertThat(WordRules.problemWith(wildcard, "~", lamp, Word.Type.NOUN)).contains(expected);
        assertThat(WordRules.problemWith(wildcard, "~", null, Word.Type.VERB)).contains(expected);
    }

    @Test
    void aCircularSynonym_isAProblem() {
        VocabularyData vocabulary = new VocabularyData();
        Word attack = vocabulary.createWord("attack", Word.Type.VERB);
        Word strike = vocabulary.createSynonym("strike", attack);

        assertThat(WordRules.problemWith(attack, "attack", strike, Word.Type.VERB))
                .contains("Cannot create circular synonym reference");
    }

    @Test
    void apply_pointsAtTheRootOfTheSynonym() {
        VocabularyData vocabulary = new VocabularyData();
        Word take = vocabulary.createWord("take", Word.Type.VERB);
        Word get = vocabulary.createSynonym("get", take);
        Word grab = vocabulary.createWord("grab", Word.Type.NOUN);

        WordRules.apply(vocabulary, grab, "Snatch", get, Word.Type.NOUN);

        assertThat(vocabulary.findWord("grab")).isEmpty();
        Word snatch = vocabulary.findWord("snatch").orElseThrow();
        assertThat(snatch).isSameAs(grab);
        assertThat(snatch.getSynonym()).isSameAs(take);
        assertThat(snatch.getType()).isEqualTo(Word.Type.VERB);
    }

    @Test
    void apply_withoutASynonym_givesTheTypeAndDropsTheSynonym() {
        VocabularyData vocabulary = new VocabularyData();
        Word take = vocabulary.createWord("take", Word.Type.VERB);
        Word get = vocabulary.createSynonym("get", take);

        List<Word> repointed = WordRules.apply(vocabulary, get, "get", null, Word.Type.NOUN);

        assertThat(get.getSynonym()).isNull();
        assertThat(get.getType()).isEqualTo(Word.Type.NOUN);
        assertThat(repointed).isEmpty();
    }

    @Test
    void apply_returnsTheWordsThatPointedAtTheEditedOne() {
        VocabularyData vocabulary = new VocabularyData();
        Word take = vocabulary.createWord("take", Word.Type.VERB);
        Word grab = vocabulary.createWord("grab", Word.Type.VERB);
        Word snatch = vocabulary.createSynonym("snatch", grab);

        List<Word> repointed = WordRules.apply(vocabulary, grab, "grab", take, Word.Type.VERB);

        assertThat(repointed).containsExactly(snatch);
        assertThat(snatch.getSynonym()).isSameAs(grab);
    }

    @Test
    void apply_aWordThatIsNotInTheVocabulary_isRefused() {
        VocabularyData vocabulary = new VocabularyData();
        Word stranger = new Word("stranger", Word.Type.NOUN);

        assertThatThrownBy(() -> WordRules.apply(vocabulary, stranger, "stranger", null, Word.Type.NOUN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Word not found: stranger");
    }

    @Test
    void wordsToRepoint_namesTheWordsThatPointAtTheWord_beforeAnythingChanges() {
        VocabularyData vocabulary = new VocabularyData();
        Word take = vocabulary.createWord("take", Word.Type.VERB);
        Word grab = vocabulary.createWord("grab", Word.Type.VERB);
        Word snatch = vocabulary.createSynonym("snatch", grab);

        assertThat(WordRules.wordsToRepoint(vocabulary, grab, take)).containsExactly(snatch);
        assertThat(WordRules.wordsToRepoint(vocabulary, grab, null)).as("without a synonym it stays a root").isEmpty();
        assertThat(grab.getSynonym()).isNull();
        assertThat(snatch.getSynonym()).isSameAs(grab);
    }

    @Test
    void pointTo_alsoGivesTheType() {
        Word take = new Word("take", Word.Type.VERB);
        Word snatch = new Word("snatch", Word.Type.NOUN);
        Word grip = new Word("grip", Word.Type.ADJECTIVE);

        WordRules.pointTo(List.of(snatch, grip), take);

        assertThat(snatch.getSynonym()).isSameAs(take);
        assertThat(snatch.getType()).isEqualTo(Word.Type.VERB);
        assertThat(grip.getSynonym()).isSameAs(take);
        assertThat(grip.getType()).isEqualTo(Word.Type.VERB);
    }

    @Test
    void aProblem_leavesTheVocabularyUnchanged() {
        VocabularyData vocabulary = new VocabularyData();
        Word attack = vocabulary.createWord("attack", Word.Type.VERB);
        Word strike = vocabulary.createSynonym("strike", attack);

        assertThatThrownBy(() -> WordRules.apply(vocabulary, attack, "assault", strike, Word.Type.VERB))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot create circular synonym reference");

        assertThat(vocabulary.findWord("attack")).containsSame(attack);
        assertThat(vocabulary.findWord("assault")).isEmpty();
        assertThat(attack.getSynonym()).isNull();
        assertThat(attack.getType()).isEqualTo(Word.Type.VERB);
    }
}
