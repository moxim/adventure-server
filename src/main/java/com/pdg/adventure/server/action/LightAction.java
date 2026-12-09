package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.Map;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LightAction extends AbstractNounItemAction {

    /** The fixed item; null when it is the one the player typed. */
    private final Item item;
    private final Integer lumen;

    public LightAction(Item anItem, Integer aLumen) {
        super(null, null);
        item = anItem;
        lumen = aLumen;
    }

    private LightAction(Integer aLumen, GameContext aGameContext, Map<String, Item> anAllItems) {
        super(aGameContext, anAllItems);
        item = null;
        lumen = aLumen;
    }

    /** An action that sets the light of whichever item the player typed. */
    public static LightAction typedItem(Integer aLumen, GameContext aGameContext, Map<String, Item> anAllItems) {
        return new LightAction(aLumen, aGameContext, anAllItems);
    }

    public boolean isTypedItem() {
        return item == null;
    }

    @Override
    public ExecutionResult execute() {
        if (isTypedItem()) {
            TypedItem typed = findTypedItem();
            return typed.item() == null ? typed.failure() : new LightAction(typed.item(), lumen).execute();
        }
        // TODO: Review needed — "alter the lumen attribute" is ambiguous between setting it
        // absolutely and incrementing it by the given amount. Implemented as an absolute set,
        // matching the "LIGHT torch 50" example (reads as "set lumen to 50", not "by 50").
        item.setLight(lumen);
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        result.setResultMessage(SystemMessageKey.SM66.defaultText()
                                                     .formatted(item.getStrippedBasicDescription(), lumen));
        return result;
    }
}
