package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.HashSet;
import java.util.Set;

import com.pdg.adventure.model.basic.DatedData;

@Document(collection = "words")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@ToString(callSuper = true)
public class Word extends DatedData {
    private String text;
    private Type type;
    @DBRef
    private Word synonym;

    protected Word() {
    }

    public Word(String aText, Word aSynonym) {
        text = aText.toLowerCase();
        Word syn = aSynonym.getSynonym();
        if (syn != null) {
            synonym = syn;
        } else {
            synonym = aSynonym;
        }
        type = aSynonym.getType();
    }

    public Word(String aText, Type aType) {
        text = aText.toLowerCase();
        type = aType;
        synonym = null;
    }

    /**
     * The word the engine knows this one by: the last of its chain of synonyms, or the word itself. Not a getter, so
     * it is never stored.
     */
    public Word root() {
        Set<String> visited = new HashSet<>(); // the editor allows no circle, but an imported file might hold one
        Word result = this;
        while (result.synonym != null && visited.add(result.text)) {
            result = result.synonym;
        }
        return result;
    }

    /** The text of the word's root, see {@link #root()}; empty without a word. */
    public static String rootText(Word aWordOrNull) {
        return aWordOrNull == null ? VocabularyData.EMPTY_STRING : aWordOrNull.root().text;
    }

    public enum Type {
        VERB,
        ADVERB,
        NOUN,
        ADJECTIVE,
        PREPOSITION,
        CONJUNCTION,
        PRONOUN
    }
}
