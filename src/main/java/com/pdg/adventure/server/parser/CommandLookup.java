package com.pdg.adventure.server.parser;

import java.util.Map;

import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.model.VocabularyData;

/**
 * How a table with the wildcard noun is searched: the Responses of an adventure, the Orders of an item and the
 * sub-workflows.
 */
public final class CommandLookup {

    private CommandLookup() {
        // static helpers only
    }

    /**
     * Whether one entry of a sub-workflow answers the typed words: the verb is the same and either adjective and noun
     * are the same, or the entry's noun is the wildcard and its adjective is the same or empty. Unlike
     * {@link #find}, which picks one group of entries, the wildcard is no fallback here. An entry without a verb
     * answers no words at all.
     */
    public static boolean matches(CommandDescription anEntry, CommandDescription aTyped) {
        if (anEntry.getVerb().isEmpty() || !anEntry.getVerb().equals(aTyped.getVerb())) {
            return false;
        }
        boolean sameAdjective = anEntry.getAdjective().equals(aTyped.getAdjective());
        if (VocabularyData.WILDCARD_NOUN.equals(anEntry.getNoun())) {
            return sameAdjective || anEntry.getAdjective().isEmpty();
        }
        return sameAdjective && anEntry.getNoun().equals(aTyped.getNoun());
    }

    /**
     * The chain answering a command: an exact verb+adjective+noun entry always wins. Failing that, an entry whose noun
     * is the wildcard ({@link VocabularyData#WILDCARD_NOUN}) answers for any noun - including none, which is what the
     * parser hands over when the player typed a word it doesn't know (it drops those). A wildcard entry for the same
     * adjective is preferred over one without an adjective.
     *
     * @return the chain, or {@code null} when the table has no answer
     */
    public static CommandChain find(Map<CommandDescription, CommandChain> aTable, CommandDescription aCommand) {
        CommandChain chain = aTable.get(aCommand);
        if (chain == null) {
            chain = aTable.get(new GenericCommandDescription(aCommand.getVerb(), aCommand.getAdjective(),
                                                             VocabularyData.WILDCARD_NOUN));
        }
        if (chain == null) {
            chain = aTable.get(new GenericCommandDescription(aCommand.getVerb(), VocabularyData.EMPTY_STRING,
                                                             VocabularyData.WILDCARD_NOUN));
        }
        return chain;
    }
}
