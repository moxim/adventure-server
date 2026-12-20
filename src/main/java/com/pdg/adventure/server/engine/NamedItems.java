package com.pdg.adventure.server.engine;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.Containable;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.tangible.Item;

/**
 * The items the player named, with the noun (and adjective) typed in the current sub-command. It is what "the item the
 * player typed" means for the actions and conditions that offer it.
 */
public class NamedItems {

    private final GameContext gameContext;

    public NamedItems(GameContext aGameContext) {
        gameContext = aGameContext;
    }

    public String noun() {
        return gameContext.getCurrentNoun();
    }

    public boolean hasNoun() {
        return !VocabularyData.EMPTY_STRING.equals(noun());
    }

    /** The items among the candidates whose noun is the typed one; of them only the item in turn, if there is one. */
    public List<Item> byNoun(Collection<? extends Containable> aCandidates) {
        Item inTurn = gameContext.getItemInTurn();
        return aCandidates.stream()
                          .filter(Item.class::isInstance)
                          .map(Item.class::cast)
                          .filter(item -> item.getNoun().equals(noun()))
                          .filter(item -> inTurn == null || item == inTurn)
                          .toList();
    }

    /** The items of one container the player named: the typed adjective narrows them whenever one of them has it. */
    public List<Item> in(Container aContainer) {
        if (aContainer == null) {
            return List.of();
        }
        List<Item> named = byNoun(aContainer.getContents());
        String adjective = gameContext.getCurrentAdjective();
        if (!VocabularyData.EMPTY_STRING.equals(adjective)
            && named.stream().anyMatch(item -> item.getAdjective().equals(adjective))) {
            return named.stream().filter(item -> item.getAdjective().equals(adjective)).toList();
        }
        return named;
    }

    /** The first of {@link #in}, if any. */
    public Optional<Item> first(Container aContainer) {
        return in(aContainer).stream().findFirst();
    }
}
