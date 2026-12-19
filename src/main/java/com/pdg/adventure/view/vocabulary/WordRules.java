package com.pdg.adventure.view.vocabulary;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;

/**
 * The rules for changing a word, as plain code: what a word's text may be, when a synonym would go
 * round in a circle, and how an edit is applied. {@link WordEditorDialogue} asks these before it
 * changes anything.
 */
final class WordRules {

    static final String CIRCULAR_SYNONYM_TEXT = "Cannot create circular synonym reference";
    static final String WILDCARD_NOUN_TEXT =
            "'" + VocabularyData.WILDCARD_NOUN + "' is the wildcard noun for responses and must stay a noun of its own";

    private WordRules() {
    }

    /**
     * One word of Unicode letters, after trimming: no digits, punctuation or a second word. This also
     * keeps a '%' out of a word, which a route parameter would otherwise decode as an escape.
     */
    static boolean isSingleWord(String aText) {
        return aText != null && aText.trim().matches("\\p{L}+");
    }

    /** Whether another word already has this text; a word's own text is not taken. */
    static boolean isTaken(VocabularyData aVocabulary, String aText, Word anEditedOrNull) {
        return aVocabulary.findWord(normalise(aText))
                          .filter(found -> anEditedOrNull == null || !found.getText().equals(anEditedOrNull.getText()))
                          .isPresent();
    }

    /** Whether pointing the word at this synonym would lead back to the word, at any depth. */
    static boolean isCircular(Word aWord, Word aSynonym) {
        Set<String> visited = new HashSet<>();
        visited.add(aWord.getText());
        Word current = aSynonym;
        while (current != null) {
            if (!visited.add(current.getText())) {
                return true;
            }
            current = current.getSynonym();
        }
        return false;
    }

    /** Why the word cannot be changed like this: the wildcard noun, a circular synonym. */
    static Optional<String> problemWith(Word aWord, String aText, Word aSynonymOrNull, Word.Type aType) {
        if (VocabularyData.WILDCARD_NOUN.equals(aWord.getText())
                && (!VocabularyData.WILDCARD_NOUN.equals(normalise(aText))
                    || aSynonymOrNull != null
                    || aType != Word.Type.NOUN)) {
            return Optional.of(WILDCARD_NOUN_TEXT);
        }
        if (aSynonymOrNull != null && isCircular(aWord, aSynonymOrNull)) {
            return Optional.of(CIRCULAR_SYNONYM_TEXT);
        }
        return Optional.empty();
    }

    /**
     * Applies the edit, pointing at the synonym's root rather than at an intermediate word.
     *
     * @return the words that now point at a synonym instead of a root
     * @throws IllegalArgumentException with the problem's text, or for a word not in the vocabulary;
     *                                  the vocabulary is then unchanged
     */
    static List<Word> apply(VocabularyData aVocabulary, Word aWord, String aText, Word aSynonymOrNull,
                            Word.Type aType) {
        problemWith(aWord, aText, aSynonymOrNull, aType).ifPresent(problem -> {
            throw new IllegalArgumentException(problem);
        });
        Word edited = aVocabulary.removeWord(aWord.getText())
                                 .orElseThrow(() -> new IllegalArgumentException("Word not found: " + aWord.getText()));

        if (aSynonymOrNull == null) {
            edited.setSynonym(null);
            edited.setType(aType);
        } else {
            edited.setSynonym(rootOf(aSynonymOrNull));
            edited.setType(aSynonymOrNull.getType());
        }
        edited.setText(normalise(aText));
        aVocabulary.addWord(edited);

        return wordsToRepoint(aVocabulary, edited, aSynonymOrNull);
    }

    /**
     * The words that point at the word and would point at a synonym instead of a root once the word
     * became a synonym of {@code aSynonymOrNull}. Changes nothing, so a caller can ask before the edit.
     */
    static List<Word> wordsToRepoint(VocabularyData aVocabulary, Word aWord, Word aSynonymOrNull) {
        return aSynonymOrNull == null ? List.of() : aVocabulary.findWordsBySynonym(aWord);
    }

    /** Points the words at the root and gives them its type, as a synonym inherits its root's type. */
    static void pointTo(Collection<Word> someWords, Word aRoot) {
        for (Word word : someWords) {
            word.setSynonym(aRoot);
            word.setType(aRoot.getType());
        }
    }

    /** The word a synonym points at, or the word itself when it is a root. */
    static Word rootOf(Word aWord) {
        return Objects.requireNonNullElse(aWord.getSynonym(), aWord);
    }

    private static String normalise(String aText) {
        return aText.toLowerCase().trim();
    }
}
