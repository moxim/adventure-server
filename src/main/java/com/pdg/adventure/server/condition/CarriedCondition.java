package com.pdg.adventure.server.condition;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import static com.pdg.adventure.server.storage.message.SystemMessageKey.SM28;

import com.pdg.adventure.server.engine.NamedItems;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.tangible.Item;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CarriedCondition extends AbstractCondition {

    /** The fixed item; null when it is whichever one the player typed. */
    @Getter
    private final Item item;
    private final transient GameContext gameContext;

    public CarriedCondition(Item anItem, GameContext aGameContext) {
        item = anItem;
        gameContext = aGameContext;
    }

    /** A condition on the item the player typed. */
    public static CarriedCondition typedItem(GameContext aGameContext) {
        return new CarriedCondition(null, aGameContext);
    }

    public boolean isTypedItem() {
        return item == null;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        Container carried = gameContext.getActorContainer();
        if (carried != null && (isTypedItem()
                                 ? !new NamedItems(gameContext).in(carried).isEmpty() : carried.contains(item))) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        } else {
            result.setExecutionState(ExecutionResult.State.FAILURE);
            result.setResultMessage(SM28.defaultText());
        }
        return result;
    }
}
