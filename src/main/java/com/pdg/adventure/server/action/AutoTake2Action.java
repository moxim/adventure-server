package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.List;
import java.util.Map;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * AutoTake2 - the adventure builder's counterpart of PAW's AUTOT: takes the item the player named with the noun of the
 * current sub-command out of one place, chosen by the author: a location, the player's pocket or an item that holds
 * things. Whether the place is within reach is not checked; that is up to the author's preconditions.
 * <p>
 * Honours the place first, then what the actor carries, then what lies where the actor is; the last two only explain
 * why nothing is taken.
 * <p>
 * Outcomes: taken (SM36); several in the place (SM61); fixed, or worn by somebody (SM8); hands full (SM27); too heavy
 * (SM43); already carried (SM25); only lying here (SM45); an item that is elsewhere, or no noun (SM52); the noun names
 * no item (SM8).
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class AutoTake2Action extends AbstractNounItemAction {

    private static final String POCKET = "pocket";

    private final Container place;
    private final String placeName;

    /** @param aPlaceName what a refusal calls the place; the container of a location has no name of its own */
    public AutoTake2Action(Container aPlace, String aPlaceName, GameContext aGameContext,
                           Map<String, Item> anAllItems) {
        super(aGameContext, anAllItems);
        place = aPlace;
        placeName = aPlaceName;
    }

    @Override
    public ExecutionResult execute() {
        if (actorCannotHandleItems()) {
            return failure(SystemMessageKey.SM8.defaultText());
        }
        if (!hasNoun()) {
            return noneInPlace();
        }
        // TODO: Review needed — PAW does not say what happens to an item that is worn; here it is not taken from the
        //  player who wears it.
        Resolution resolution = resolve(place, item -> item.isContainable() && !item.isWorn(),
                                        List.of(pocket(), here()));
        if (resolution.where() == pocket()) { // also when the place is the actor's own pocket
            return failure(SystemMessageKey.SM25.defaultText().formatted(resolution.name()));
        }
        return switch (resolution.kind()) {
            case FOUND -> take(resolution.item());
            case AMBIGUOUS -> ambiguity();
            case UNSUITABLE -> failure(SystemMessageKey.SM8.defaultText());
            case ELSEWHERE -> failure(SystemMessageKey.SM45.defaultText().formatted(resolution.name(), nameOfPlace()));
            case NONE -> isKnownObject() ? noneInPlace() : failure(SystemMessageKey.SM8.defaultText());
        };
    }

    private ExecutionResult noneInPlace() {
        return failure(SystemMessageKey.SM52.defaultText().formatted(nameOfPlace()));
    }

    private String nameOfPlace() {
        return place == gameContext().getPocket() ? POCKET : placeName;
    }
}
