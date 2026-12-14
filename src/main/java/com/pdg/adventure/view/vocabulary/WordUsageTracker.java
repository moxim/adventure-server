package com.pdg.adventure.view.vocabulary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.view.support.ActionScanner;

public class WordUsageTracker {

    private static final String DIRECTION_TEXT = "Direction";
    private final AdventureData adventureData;
    private final VocabularyData vocabularyData;

    public WordUsageTracker(AdventureData adventureData, VocabularyData vocabularyData) {
        this.adventureData = adventureData;
        this.vocabularyData = vocabularyData;
    }

    List<WordUsage> getAllWordUsages(Word targetWord) {
        List<WordUsage> usages = new ArrayList<>();
        if (adventureData == null || targetWord == null) {
            return usages;
        }

        // Check whether other words are synonyms of this one
        if (vocabularyData != null) {
            checkSynonyms(targetWord, usages);
        }

        usages.addAll(findWordUsagesInAdventure(targetWord));

        return usages;
    }

    private void checkSynonyms(final Word targetWord, final List<WordUsage> usages) {
        for (Word word : vocabularyData.getWords()) {
            if (word.getSynonym() != null && word.getSynonym().getId().equals(targetWord.getId())) {
                usages.add(new WordUsage("Synonym", word.getText() + " (" + word.getType() + ")", "Word"));
            }
        }
    }

    List<WordUsage> findWordUsagesInAdventure(final Word targetWord) {
        List<WordUsage> usages = new ArrayList<>();
        Set<ItemData> visitedItems = Collections.newSetFromMap(new IdentityHashMap<>());

        if (adventureData.getLocationData() != null) {
            for (LocationData location : adventureData.getLocationData().values()) {
                checkDescriptionUsage(location.getDescriptionData(), targetWord, "Location", location.getId(), usages);
                if (location.getDirectionsData() != null) {
                    for (DirectionData direction : location.getDirectionsData()) {
                        checkDescriptionUsage(direction.getDescriptionData(), targetWord, DIRECTION_TEXT,
                                              direction.getId(), usages);
                    }
                }
                if (location.getItemContainerData() != null) {
                    checkItemDescriptions(location.getItemContainerData().getItems(), targetWord, visitedItems, usages);
                }
            }
        }
        if (adventureData.getPlayerPocket() != null) {
            checkItemDescriptions(adventureData.getPlayerPocket().getItems(), targetWord, visitedItems, usages);
        }

        for (ActionScanner.ScannedCommand scanned : ActionScanner.scanCommands(adventureData)) {
            checkCommandDataUsage(scanned.command(), targetWord, typeOf(scanned.origin()),
                                  idOf(scanned.commandSpecification(), scanned.origin()), usages);
        }
        for (ActionScanner.ScannedCondition scanned : ActionScanner.scanConditions(adventureData,
                                                                                    PreConditionData.class)) {
            checkConditionUsage(scanned, targetWord, usages);
        }
        return usages;
    }

    /** Descriptions of the items in a container, and of the items nested in them. */
    private void checkItemDescriptions(final List<ItemData> items, final Word targetWord,
                                       final Set<ItemData> visitedItems, final List<WordUsage> usages) {
        if (items == null) {
            return;
        }
        for (ItemData item : items) {
            if (item != null && visitedItems.add(item)) {
                checkDescriptionUsage(item.getDescriptionData(), targetWord, "Item", item.getId(), usages);
                if (item instanceof ItemContainerData nested) {
                    checkItemDescriptions(nested.getItems(), targetWord, visitedItems, usages);
                }
            }
        }
    }

    /** What kind of place holds a command: a location, an item, an exit, a workflow list or a sub-workflow. */
    private static String typeOf(final ActionScanner.Origin origin) {
        if (origin.source() == null) {
            return "Location";
        }
        if (origin.holderItemId() != null) {
            return "Item";
        }
        if (origin.subWorkflowId() != null) {
            return origin.source();
        }
        return switch (origin.source()) {
            case "Workflow I entry", "Workflow II entry", "Response" -> origin.source();
            default -> DIRECTION_TEXT;
        };
    }

    private static String idOf(final String commandSpec, final ActionScanner.Origin origin) {
        if (origin.source() == null) {
            return origin.locationId();
        }
        if (origin.holderItemId() != null) {
            return origin.holderItemId();
        }
        return origin.locationId() == null ? commandSpec : origin.source();
    }

    /**
     * The conditions on the second noun, second adjective, preposition and adverb hold a word's text, not the word
     * itself. They count as a use of the word with that text and type.
     */
    private void checkConditionUsage(final ActionScanner.ScannedCondition scanned, final Word targetWord,
                                     final List<WordUsage> usages) {
        ActionScanner.Origin origin = scanned.origin();
        String usageType = switch (scanned.condition()) {
            case Noun2ConditionData c when namesWord(c.getNoun2Text(), Word.Type.NOUN, targetWord) -> "Noun2 Condition";
            case Adjective2ConditionData c when namesWord(c.getAdjective2Text(), Word.Type.ADJECTIVE, targetWord) ->
                    "Adjective2 Condition";
            case PrepositionConditionData c when namesWord(c.getPrepositionText(), Word.Type.PREPOSITION,
                                                           targetWord) -> "Preposition Condition";
            case AdverbConditionData c when namesWord(c.getAdverbText(), Word.Type.ADVERB, targetWord) ->
                    "Adverb Condition";
            default -> null;
        };
        if (usageType != null) {
            usages.add(new WordUsage(usageType, idOf(scanned.commandSpecification(), origin),
                                     typeOf(origin)));
        }
    }

    private static boolean namesWord(final String text, final Word.Type type, final Word targetWord) {
        return type == targetWord.getType() && text != null && text.equalsIgnoreCase(targetWord.getText());
    }

    private void checkDescriptionUsage(com.pdg.adventure.model.basic.DescriptionData description, Word targetWord,
                                       String type, String id, List<WordUsage> usages) {
        if (description == null) return;

        if (description.getAdjective() != null && description.getAdjective().getId().equals(targetWord.getId())) {
            usages.add(new WordUsage("Adjective", id, type));
        }
        if (description.getNoun() != null && description.getNoun().getId().equals(targetWord.getId())) {
            usages.add(new WordUsage("Noun", id, type));
        }
    }

    private void checkCommandDataUsage(CommandData command, Word targetWord, String type, String id,
                                       List<WordUsage> usages) {
        if (command == null || command.getCommandDescription() == null) return;

        com.pdg.adventure.model.basic.CommandDescriptionData cmdDesc = command.getCommandDescription();
        if (cmdDesc.getVerb() != null && cmdDesc.getVerb().getId().equals(targetWord.getId())) {
            usages.add(new WordUsage("Verb in Command", id, type));
        }
        if (cmdDesc.getAdjective() != null && cmdDesc.getAdjective().getId().equals(targetWord.getId())) {
            usages.add(new WordUsage("Adjective in Command", id, type));
        }
        if (cmdDesc.getNoun() != null && cmdDesc.getNoun().getId().equals(targetWord.getId())) {
            usages.add(new WordUsage("Noun in Command", id, type));
        }
    }

    /** "Location" becomes "Locations", "Workflow I entry" becomes "Workflow I entries". */
    static String plural(final String type) {
        return type.endsWith("y") ? type.substring(0, type.length() - 1) + "ies" : type + "s";
    }

    // Build the message with grouped usages
    StringBuilder createUsagesText(final List<WordUsage> usages, int maxUsagesToShow) {
        // Group usages by type
        Map<String, List<WordUsage>> groupedUsages = new HashMap<>();

        for (var i = 0; i < Math.min(usages.size(), Math.max(usages.size(), maxUsagesToShow)); i++) {
            WordUsage usage = usages.get(i);
            String key = usage.itemType;
            groupedUsages.computeIfAbsent(key, _ -> new ArrayList<>()).add(usage);
        }

        StringBuilder message = new StringBuilder("Found ");
        message.append(usages.size()).append(" usage(s):\n\n");
        message.append(createGroupedUsages(groupedUsages));

        return message;
    }

        // Display grouped usages
    private static StringBuilder createGroupedUsages(final Map<String, List<WordUsage>> groupedUsages) {
        StringBuilder message = new StringBuilder();
        for (var entry : groupedUsages.entrySet()) {
            String groupType = entry.getKey();
            message.append("▶ ").append(plural(groupType)).append(":\n");
            for (WordUsage usage : entry.getValue()) {
                message.append("  • ").append(usage.itemId);
                if (!usage.usageType.equals(groupType)) {
                    message.append(" (").append(usage.usageType).append(")");
                }
                message.append("\n");
            }
            message.append("\n");
        }
        return message;
    }

}
