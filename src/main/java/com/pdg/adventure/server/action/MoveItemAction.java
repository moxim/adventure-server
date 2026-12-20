package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.Map;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * Moves an item into a container. The item is either fixed, or - for a command like "give ~" - the one the player
 * named with the noun of the current sub-command, looked for among what the actor carries and what lies where the
 * actor is (see {@link #typedItemTo}).
 */
@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MoveItemAction extends AbstractNounItemAction {

    /** The fixed item; null when the item is the one the player typed. */
    private final Item target;
    private final Container destination;

    public MoveItemAction(Item aTarget, Container aDestination) {
        super(null, null);
        target = aTarget;
        destination = aDestination;
    }

    private MoveItemAction(Container aDestination, GameContext aGameContext, Map<String, Item> anAllItems) {
        super(aGameContext, anAllItems);
        target = null;
        destination = aDestination;
    }

    /** An action that moves whichever item the player typed. */
    public static MoveItemAction typedItemTo(Container aDestination, GameContext aGameContext,
                                             Map<String, Item> anAllItems) {
        return new MoveItemAction(aDestination, aGameContext, anAllItems);
    }

    public boolean isTypedItem() {
        return target == null;
    }

    @Override
    public ExecutionResult execute() {
        if (isTypedItem()) {
            return executeForTypedItem();
        }
        return move(target);
    }

    private ExecutionResult executeForTypedItem() {
        TypedItem typed = findTypedItem();
        return typed.item() == null ? typed.failure() : move(typed.item());
    }

    private ExecutionResult move(Item anItem) {
        if (destination.getSize() >= destination.getMaxSize()) {
            return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM54.defaultText().formatted(
                    destination.getStrippedBasicDescription()));
        }
        Container parentContainer = anItem.getParentContainer();
        if (parentContainer == destination) {
            return moved(anItem, new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        }
        // The destination takes the item first: one it refuses stays where it is.
        ExecutionResult result = destination.add(anItem);
        if (result.getExecutionState() != ExecutionResult.State.SUCCESS) {
            return result;
        }
        if (parentContainer != null) {
            if (parentContainer.remove(anItem).getExecutionState() != ExecutionResult.State.SUCCESS) {
                destination.remove(anItem);
                anItem.setParentContainer(parentContainer);
                return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM55.defaultText()
                        .formatted(destination.getStrippedBasicDescription()));
            }
            anItem.setParentContainer(destination); // removing it from the old container cleared this
        }
        anItem.setIsWorn(false);
        return moved(anItem, result);
    }

    private ExecutionResult moved(Item anItem, ExecutionResult aResult) {
        aResult.setResultMessage(SystemMessageKey.SM56.defaultText().formatted(anItem.getStrippedBasicDescription(),
                                                                               destination.getStrippedBasicDescription()));
        return aResult;
    }
}
