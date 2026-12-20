package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.pdg.adventure.server.engine.NamedItems;
import com.pdg.adventure.api.Containable;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * Base for the AutoTake/AutoDrop actions, which - unlike Take/Drop - are not bound to one item: they
 * resolve the item from the noun (and adjective) the player typed in the current sub-command,
 * the way the original PAW's AUTOG/AUTOD look the noun up in the object word table.
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
abstract class AbstractNounItemAction extends AbstractAction {

    private final transient GameContext gameContext;
    private final transient NamedItems namedItems;
    private final transient Map<String, Item> allItems;

    AbstractNounItemAction(GameContext aGameContext, Map<String, Item> anAllItems) {
        gameContext = aGameContext;
        namedItems = new NamedItems(aGameContext);
        allItems = anAllItems;
    }

    /** The items the player named; {@code gameContext} is null for the fixed forms, which never look. */
    NamedItems namedItems() {
        return namedItems;
    }

    GameContext gameContext() {
        return gameContext;
    }

    Container pocket() {
        return gameContext.getActorContainer();
    }

    Container here() {
        return gameContext.getActorPlace();
    }

    /** A character that holds nothing, or is nowhere, can do nothing with items. */
    boolean actorCannotHandleItems() {
        return pocket() == null || here() == null;
    }

    String noun() {
        return namedItems.noun();
    }

    boolean hasNoun() {
        return namedItems.hasNoun();
    }

    String verb() {
        return gameContext.getCurrentVerb();
    }

    /** True if the typed noun names an item anywhere in the adventure (i.e. it is an "object"). */
    boolean isKnownObject() {
        return !itemsNamedByNoun(allItems.values()).isEmpty();
    }

    /** The message for a clash inside the honoured container, e.g. "Which suit should I take?" (SM61). */
    ExecutionResult ambiguity() {
        return failure(SystemMessageKey.SM61.defaultText().formatted(noun(), verb()));
    }

    /**
     * Finds the item the player means, the way the original PAW tells AUTOG/AUTOD apart: every action <b>honours one
     * container first</b> (AutoTake the location, the others the pocket) and only a clash <i>inside</i> that container
     * is ambiguous - the other container is consulted only to explain why nothing happened.
     * <ol>
     *   <li>Candidates are the items of both containers named by the typed noun. A typed adjective narrows them to
     *   the exact-adjective ones whenever any exists in either container; otherwise it is ignored.</li>
     *   <li>If the honoured container holds candidates, those that are <i>suitable</i> (e.g. worn, for remove) decide:
     *   one distinct item is {@link Kind#FOUND}, several are {@link Kind#AMBIGUOUS}, none is {@link Kind#UNSUITABLE}.
     *   Items with the same adjective count as one - identical coins are not a question.</li>
     *   <li>Otherwise candidates in the other container are {@link Kind#ELSEWHERE}; no candidates at all is
     *   {@link Kind#NONE}.</li>
     * </ol>
     */
    Resolution resolve(Container aHonoured, Container anOther, Predicate<Item> aSuitable) {
        return resolve(aHonoured, aSuitable, List.of(anOther));
    }

    /** The same with any number of other containers: the first of them with a candidate is where the item is. */
    Resolution resolve(Container aHonoured, Predicate<Item> aSuitable, List<Container> someOthers) {
        Predicate<Item> meant = matchesTypedAdjective(Stream.concat(Stream.of(aHonoured), someOthers.stream()));
        List<Item> honoured = itemsNamedByNoun(aHonoured.getContents()).stream().filter(meant).toList();
        if (!honoured.isEmpty()) {
            List<Item> suitable = honoured.stream().filter(aSuitable).toList();
            if (suitable.isEmpty()) {
                return new Resolution(Kind.UNSUITABLE, honoured.getFirst(), nameOf(honoured), aHonoured);
            }
            Kind kind = distinctAdjectives(suitable) > 1 ? Kind.AMBIGUOUS : Kind.FOUND;
            return new Resolution(kind, suitable.getFirst(), nameOf(suitable), aHonoured);
        }
        for (Container container : someOthers) {
            List<Item> other = itemsNamedByNoun(container.getContents()).stream().filter(meant).toList();
            if (!other.isEmpty()) {
                return new Resolution(Kind.ELSEWHERE, other.getFirst(), nameOf(other), container);
            }
        }
        return new Resolution(Kind.NONE, null, noun(), null);
    }

    /** Items with the typed adjective only, if any of the containers has one; otherwise the adjective is ignored. */
    private Predicate<Item> matchesTypedAdjective(Stream<Container> someContainers) {
        String adjective = gameContext.getCurrentAdjective();
        boolean counts = !VocabularyData.EMPTY_STRING.equals(adjective)
                         && someContainers.flatMap(container -> itemsNamedByNoun(container.getContents()).stream())
                                          .anyMatch(item -> item.getAdjective().equals(adjective));
        return item -> !counts || item.getAdjective().equals(adjective);
    }

    /** Moves the item into the pocket (SM36) unless that is more than the actor can carry (SM27, SM43). */
    ExecutionResult take(Item anItem) {
        Optional<String> refusal = CarryLimits.refusalFor(pocket(), anItem);
        if (refusal.isPresent()) {
            return failure(refusal.get());
        }
        ExecutionResult result = new MoveItemAction(anItem, pocket()).execute();
        if (result.getExecutionState() == ExecutionResult.State.SUCCESS) {
            result.setResultMessage(SystemMessageKey.SM36.defaultText().formatted(anItem.getStrippedBasicDescription()));
        }
        return result;
    }

    private List<Item> itemsNamedByNoun(Collection<? extends Containable> aCandidates) {
        return namedItems.byNoun(aCandidates);
    }

    /**
     * For an action that works on "the item the player typed": the item - one the actor carries, else one lying where
     * the actor is - or the reason there is none.
     */
    TypedItem findTypedItem() {
        if (actorCannotHandleItems()) {
            return new TypedItem(null, failure(SystemMessageKey.SM8.defaultText()));
        }
        if (!hasNoun()) {
            return new TypedItem(null, failure(SystemMessageKey.SM28.defaultText()));
        }
        // TODO: Review needed — an item that lies here, not carried, counts too (give it, though it is on the floor);
        //  an author who wants only carried items adds a Carried precondition. A clash among items that all lie here
        //  is not asked about: the first one is taken.
        Resolution resolution = resolve(pocket(), here(), item -> true);
        return switch (resolution.kind()) {
            case FOUND, ELSEWHERE -> new TypedItem(resolution.item(), null);
            case AMBIGUOUS -> new TypedItem(null, ambiguity());
            case UNSUITABLE, NONE -> new TypedItem(null, failure(
                    isKnownObject() ? SystemMessageKey.SM28.defaultText() : SystemMessageKey.SM8.defaultText()));
        };
    }

    /** @param item the item the player named; null when there is none, and then {@code failure} says why */
    record TypedItem(Item item, ExecutionResult failure) {
    }

    private static long distinctAdjectives(List<Item> someItems) {
        return someItems.stream().map(Item::getAdjective).distinct().count();
    }

    // One distinct item can be named; with several the player only gave a noun, so the message uses just that.
    private String nameOf(List<Item> someItems) {
        return distinctAdjectives(someItems) == 1 ? someItems.getFirst().getStrippedBasicDescription() : noun();
    }

    enum Kind {
        /** No item of that noun in either container. */
        NONE,
        /** Exactly one distinct, suitable item in the honoured container. */
        FOUND,
        /** Several distinct, suitable items in the honoured container. */
        AMBIGUOUS,
        /** Items in the honoured container, but none is suitable (e.g. all worn, for drop). */
        UNSUITABLE,
        /** Items only in another container. */
        ELSEWHERE
    }

    /**
     * @param item the item found, or the first candidate for UNSUITABLE/ELSEWHERE; null for NONE
     * @param name what to call it in a message: its description, or the typed noun when several were possible
     * @param where the container the candidates are in; null for NONE
     */
    record Resolution(Kind kind, Item item, String name, Container where) {
    }

    static ExecutionResult failure(String aMessage) {
        return new CommandExecutionResult(ExecutionResult.State.FAILURE, aMessage);
    }
}
