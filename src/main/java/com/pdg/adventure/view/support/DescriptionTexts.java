package com.pdg.adventure.view.support;

import com.pdg.adventure.api.Describable;
import com.pdg.adventure.api.Ided;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.view.location.LocationDescriptionAdapter;

/** How the views write descriptions, commands, words and ids: shortened to fit a grid column. */
public final class DescriptionTexts {

    public static final int MAX_TEXT_IN_GRID = 32;
    public static final int MAX_ID_LENGTH = 26;

    private DescriptionTexts() {
    }

    public static String formatId(Ided anIdedData) {
        if (anIdedData == null) {
            return "";
        }
        String id = anIdedData.getId();
        if (id == null || id.isEmpty()) {
            return "";
        }
        return formatId(id);
    }

    public static String formatId(String anIdedData) {
        return anIdedData.substring(0, Math.min(MAX_ID_LENGTH, anIdedData.length()));
    }

    public static String getLocationsShortedDescription(LocationData location) {
        if (location == null) {
            return "";
        }
        final DescriptionData locationDescriptionData = location.getDescriptionData();
        Word nounWord = locationDescriptionData.getNoun();
        String noun = nounWord.getText();

        Word adjectiveWord = locationDescriptionData.getAdjective();
        String adjective = adjectiveWord == null ? null : adjectiveWord.getText();

        if (noun == null || noun.isEmpty()) {
            return locationDescriptionData.getShortDescription();
        }
        return getShortDescription(noun, adjective);
    }

    public static String getLocationsShortedDescription(LocationDescriptionAdapter location) {
        if (location == null) {
            return "";
        }
        final String noun = location.getNoun();
        if (noun == null || noun.isEmpty()) {
            return location.getShortDescription();
        }
        final String adjective = location.getAdjective();
        return getShortDescription(noun, adjective);
    }

    private static String getShortDescription(String noun, String adjective) {
        if (noun == null || noun.isEmpty()) {
            return "";
        }
        if (adjective == null || adjective.isEmpty()) {
            return noun;
        }

        String shortDescription = adjective + " " + noun;
        return restrictToLength(shortDescription, MAX_TEXT_IN_GRID);
    }

    public static String formatDescription(LocationData aLocationData) {
        return formatDescription(aLocationData.getDescriptionData());
    }

    public static String formatDescription(ItemData anItem) {
        return formatDescription(anItem.getDescriptionData());
    }

    public static String formatDescription(CommandDescriptionData aCommandDescription) {
        if (aCommandDescription == null) {
            return "";
        }
        String noun = getWordText(aCommandDescription.getNoun());
        String adjective = getWordText(aCommandDescription.getAdjective());
        String verb = getWordText(aCommandDescription.getVerb());

        // Combine non-empty parts
        StringBuilder command = new StringBuilder();
        if (!verb.isEmpty()) {
            command.append(verb);
        }
        if (!adjective.isEmpty()) {
            if (!command.isEmpty()) {
                command.append(" ");
            }
            command.append(adjective);
        }
        if (!noun.isEmpty()) {
            if (!command.isEmpty()) {
                command.append(" ");
            }
            command.append(noun);
        }
        return restrictToLength(command.toString(), MAX_TEXT_IN_GRID);
    }

    public static String formatDescription(Describable aDescribable) {
        String shortDescription = aDescribable.getShortDescription();
        if (shortDescription.isEmpty()) {
            shortDescription = getShortDescription(aDescribable.getNoun(), aDescribable.getAdjective());
        }
        return restrictToLength(shortDescription, MAX_TEXT_IN_GRID);
    }

    public static String formatDescription(DescriptionData aDescriptionData) {
        String shortDescription = aDescriptionData.getShortDescription();
        if (shortDescription.isEmpty()) {
            shortDescription = getWordText(aDescriptionData.getAdjective()) + " " +
                               getWordText(aDescriptionData.getNoun());
        }
        return restrictToLength(shortDescription, MAX_TEXT_IN_GRID);
    }

    /**
     * What messages and usage lists call an entry: its short description in full, or adjective and noun without one. Only an entry
     * that has none of these is named by its id.
     */
    public static String nameOf(Describable aDescribable) {
        return nameOf(aDescribable.getShortDescription(), aDescribable.getAdjective(), aDescribable.getNoun(),
                      aDescribable.getId());
    }

    /** As {@link #nameOf(Describable)}. */
    public static String nameOf(ItemData anItem) {
        return nameOf(anItem.getDescriptionData(), anItem.getId());
    }

    /** As {@link #nameOf(Describable)}. */
    public static String nameOf(LocationData aLocation) {
        return nameOf(aLocation.getDescriptionData(), aLocation.getId());
    }

    /** As {@link #nameOf(Describable)}, but without a description an exit is named by the words that lead through it. */
    public static String nameOf(DirectionData anExit) {
        CommandData command = anExit.getCommandData();
        String words = command == null || command.getCommandDescription() == null
                       ? "" : getDescriptionText(command.getCommandDescription());
        return nameOf(anExit.getDescriptionData(), words.isEmpty() ? "unknown" : words);
    }

    private static String nameOf(DescriptionData aDescription, String anId) {
        if (aDescription == null) {
            return anId;
        }
        return nameOf(aDescription.getShortDescription(), aDescription.getSafeAdjective(), aDescription.getSafeNoun(),
                      anId);
    }

    private static String nameOf(String aShortDescription, String anAdjective, String aNoun, String anId) {
        if (aShortDescription != null && !aShortDescription.isBlank()) {
            return aShortDescription.strip();
        }
        String words = (anAdjective + " " + aNoun).strip();
        return words.isEmpty() ? anId : words;
    }

    public static String getDescriptionText(DescriptionData aDescriptionData) {
        String shortDescription = aDescriptionData.getShortDescription();
        if (!shortDescription.isEmpty()) {
            return shortDescription;
        }
        return aDescriptionData.getSafeAdjective() + " " + aDescriptionData.getSafeNoun();
    }

    public static String getDescriptionText(CommandDescriptionData aCommandDescriptionData) {
        StringBuilder result = new StringBuilder();

        String verb = getWordText(aCommandDescriptionData.getVerb());
        String adjective = getWordText(aCommandDescriptionData.getAdjective());
        String noun = getWordText(aCommandDescriptionData.getNoun());

        if (!verb.isEmpty()) {
            result.append(verb);
        }
        if (!adjective.isEmpty()) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(adjective);
        }
        if (!noun.isEmpty()) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(noun);
        }

        return result.toString();
    }

    private static String restrictToLength(String aText, int maxLength) {
        if (aText.length() <= maxLength) {
            return aText;
        }
        return aText.substring(0, maxLength) + "...";
    }

    public static String getWordText(Word aWord) {
        return aWord == null ? "" : aWord.getText();
    }
}
