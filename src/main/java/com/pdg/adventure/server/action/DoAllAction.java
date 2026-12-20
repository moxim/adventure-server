package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.server.engine.CommandDispatcher;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.TypedWords;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * Runs the typed command again for every item that fits (PAW's DOALL): {@code take all} becomes {@code take lamp},
 * {@code take coin} and so on, each dispatched as if it had been typed. It always succeeds.
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class DoAllAction extends AbstractAction {

    private static final Logger LOG = LoggerFactory.getLogger(DoAllAction.class);

    @Getter
    private final DoAllScope scope;
    @Getter
    private final Container place;
    private final transient GameContext gameContext;
    private final transient CommandDispatcher dispatcher;

    /** @param aPlace where the items are, for {@link DoAllScope#INSIDE}; not looked at otherwise */
    public DoAllAction(DoAllScope aScope, Container aPlace, GameContext aGameContext) {
        scope = aScope;
        place = aPlace;
        gameContext = aGameContext;
        dispatcher = new CommandDispatcher(aGameContext);
    }

    // TODO: Review needed — PAW does not say what Do All answers; here it always succeeds, so later actions run.
    @Override
    public ExecutionResult execute() {
        TypedWords typed = TypedWords.of(gameContext);
        if (gameContext.isRunningDoAll() || !gameContext.isMatchingWords() || isMissing(typed.verb())) {
            LOG.warn("Do All does nothing: it is inside another one, or there is no typed command to repeat");
            return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        }
        List<Item> items = itemsFor(typed);
        if (items.isEmpty()) {
            return new CommandExecutionResult(ExecutionResult.State.SUCCESS, SystemMessageKey.SM84.defaultText());
        }
        gameContext.setRunningDoAll(true);
        try {
            return new CommandExecutionResult(ExecutionResult.State.SUCCESS,
                                              String.join(System.lineSeparator(), repeat(typed, items)));
        } finally {
            // Workflow II runs after this command and must see what the player typed
            typed.putInto(gameContext);
            gameContext.setItemInTurn(null);
            gameContext.setRunningDoAll(false);
        }
    }

    private List<String> repeat(TypedWords someWords, List<Item> someItems) {
        List<String> texts = new ArrayList<>();
        Set<String> refusals = new HashSet<>();
        for (Item item : someItems) {
            if (isDue(item)) { // an earlier item's command may have moved or changed it
                TypedWords words = someWords.withItem(item);
                words.putInto(gameContext);
                gameContext.setItemInTurn(item);
                ExecutionResult result;
                try {
                    result = dispatcher.dispatch(words.toDescription());
                } catch (QuitException quit) {
                    throw quit.after(String.join(System.lineSeparator(), texts), System.lineSeparator());
                }
                String text = result.getResultMessage();
                boolean refused = result.getExecutionState() == ExecutionResult.State.FAILURE
                                  || gameContext.isRefusedInSubWorkflow();
                // TODO: Review needed — that the same refusal is told only once is our choice, not PAW's.
                boolean isNews = !refused || refusals.add(text);
                if (text != null && !text.isBlank() && isNews) {
                    texts.add(text);
                }
                if (isHandsFull(text)) {
                    break;
                }
            }
        }
        return texts;
    }

    // TODO: Review needed — a success text of the author's that ends with SM27 stops the loop, too.
    // A called sub-workflow succeeds even if its AutoTake did not, and may have said something before.
    private static boolean isHandsFull(String aText) {
        String handsFull = SystemMessageKey.SM27.defaultText();
        return aText != null && !handsFull.isBlank() && aText.endsWith(handsFull);
    }

    private List<Item> itemsFor(TypedWords someWords) {
        Container source = source();
        if (source == null) {
            return List.of();
        }
        List<Item> items = source.getContents().stream()
                                 .filter(Item.class::isInstance).map(Item.class::cast)
                                 .filter(item -> !isMissing(item.getNoun()) && isDue(item))
                                 .toList();
        List<Item> exceptions = namedSecond(items, someWords);
        return items.stream().filter(item -> !exceptions.contains(item)).toList();
    }

    /**
     * The bag in "put all in bag". With an adjective it is the items that have it, or else those that have none; an item
     * with another adjective is not meant.
     */
    private static List<Item> namedSecond(List<Item> someItems, TypedWords someWords) {
        if (isMissing(someWords.noun2())) {
            return List.of();
        }
        List<Item> named = someItems.stream().filter(item -> item.getNoun().equals(someWords.noun2())).toList();
        if (isMissing(someWords.adjective2())) {
            return named;
        }
        List<Item> exact = named.stream().filter(item -> someWords.adjective2().equals(item.getAdjective())).toList();
        return exact.isEmpty() ? named.stream().filter(item -> isMissing(item.getAdjective())).toList() : exact;
    }

    private boolean isDue(Item anItem) {
        Container source = source();
        return source != null && source.contains(anItem) && anItem != gameContext.getActor() && switch (scope) {
            case HERE, INSIDE -> anItem.isContainable();
            case DROPPABLE -> !anItem.isWorn();
            case WEARABLE -> anItem.isWearable() && !anItem.isWorn();
            case WORN -> anItem.isWorn();
        };
    }

    private Container source() {
        return switch (scope) {
            case HERE -> gameContext.getActorPlace();
            case INSIDE -> place;
            case DROPPABLE, WEARABLE, WORN -> gameContext.getActorContainer();
        };
    }

    private static boolean isMissing(String aWord) {
        return aWord == null || VocabularyData.EMPTY_STRING.equals(aWord);
    }
}
