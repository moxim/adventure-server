package com.pdg.adventure.server.support;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

import com.pdg.adventure.api.Ided;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.DescriptionData;

public class DescriptionProvider implements Ided {
    public static final String NOUN_MISSING_MESSAGE = "The noun is mandatory.";
    private String id;
    // What the thing is found by: root words, as the parser hands them over.
    @Getter
    private final String noun;
    @Getter
    @Setter
    private String adjective;
    // What the player reads, if the author's words are synonyms of those above; null when they are the same.
    private String shownNoun;
    private String shownAdjective;
    @Setter
    private String shortDescription;
    @Setter
    private String longDescription;

    public DescriptionProvider(String noun) {
        this(null, noun);
    }

    public DescriptionProvider(String adjective, String noun) {
        this.adjective = adjective != null ? adjective : VocabularyData.EMPTY_STRING;
        this.noun = noun;
        this.id = UUID.randomUUID().toString();
    }

    public DescriptionProvider(Word adjective, Word noun) {
        this.adjective = adjective != null && adjective.getText() != null ? adjective.getText() :
                         VocabularyData.EMPTY_STRING;
        this.noun = noun.getText();
        this.id = UUID.randomUUID().toString();
    }

    public DescriptionProvider(DescriptionData descriptionData) {
        this(
                descriptionData.getAdjective() != null ? descriptionData.getAdjective().getText() : VocabularyData.EMPTY_STRING,
                descriptionData.getNoun() != null ? descriptionData.getNoun().getText() : VocabularyData.EMPTY_STRING
        );
        setShortDescription(descriptionData.getShortDescription() != null ? descriptionData.getShortDescription() : VocabularyData.EMPTY_STRING);
        setLongDescription(descriptionData.getLongDescription() != null ? descriptionData.getLongDescription() : VocabularyData.EMPTY_STRING);
    }

    /** The author's own words, shown to the player instead of the root words the thing is found by. */
    public void setShownWords(String anAdjective, String aNoun) {
        shownAdjective = anAdjective;
        shownNoun = aNoun;
    }

    public String getShownNoun() {
        return shownNoun == null ? noun : shownNoun;
    }

    public String getShownAdjective() {
        return shownAdjective == null ? adjective : shownAdjective;
    }

    private void validateParameters(String noun) {
        if (noun == null || noun.trim().isEmpty()) {
            throw new IllegalArgumentException(NOUN_MISSING_MESSAGE);
        }
    }

    private void validateParameters(Word noun) {
        if (noun == null || noun.getText() == null || noun.getText().trim().isEmpty()) {
            throw new IllegalArgumentException(NOUN_MISSING_MESSAGE);
        }
    }

    public String getShortDescription() {
        if (shortDescription == null || shortDescription.isEmpty()) {
            shortDescription = getBasicDescription();
        }
        return shortDescription;
    }
    public String getStrippedShortDescription() {
        String shortDesc = getShortDescription();
        return ArticleProvider.stripLeadingArticlesAndPronouns(shortDesc);
    }

    public String getEnrichedShortDescription(String description) {
        return ArticleProvider.prependIndefiniteArticle(
                description != null && !description.isEmpty() ? description : getBasicDescription());
    }

    public String getLongDescription() {
        if (longDescription == null || longDescription.isEmpty()) {
            longDescription = getShortDescription();
        }
        return longDescription;
    }

    public String getBasicDescription() {
        StringBuilder result = new StringBuilder();
        String shown = getShownAdjective();
        if (shown != null && !shown.isEmpty()) {
            result.append(shown).append(" ");
        }
        result.append(getShownNoun());
        if (result.isEmpty()) {
            result.append(getShortDescription());
        }
        return result.toString();
    }

    public String getStrippedBasicDescription() {
        String basicDesc = getBasicDescription();
        return ArticleProvider.stripLeadingArticlesAndPronouns(basicDesc);
    }

    public String getEnrichedBasicDescription() {
        return ArticleProvider.prependDefiniteArticle(getBasicDescription());
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void setId(String anId) {
        id = anId;
    }

    @Override
    public String toString() {
        return "DescriptionProvider{" +
               "id='" + id + '\'' +
               ", noun='" + noun + '\'' +
               ", adjective='" + adjective + '\'' +
               ", shortDescription='" + shortDescription + '\'' +
               ", longDescription='" + longDescription + '\'' +
               '}';
    }
}
