package com.pdg.adventure.server.condition;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.NamedItems;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.api.Wearable;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class WornCondition extends AbstractCondition {

    /** The fixed item; null when it is whichever one the player typed. */
    @Getter
    private final Wearable thing;
    private final transient GameContext gameContext;

    public WornCondition(Wearable aThing) {
        thing = aThing;
        gameContext = null;
    }

    private WornCondition(GameContext aGameContext) {
        thing = null;
        gameContext = aGameContext;
    }

    /** A condition on the item the player typed: worn, among what the actor carries. */
    public static WornCondition typedItem(GameContext aGameContext) {
        return new WornCondition(aGameContext);
    }

    public boolean isTypedItem() {
        return thing == null;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (isTypedItem() ? someNamedItemIsWorn() : thing.isWorn()) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        } else {
            result.setExecutionState(ExecutionResult.State.FAILURE);
            result.setResultMessage(SystemMessageKey.SM50.defaultText().formatted(
                    isTypedItem() ? gameContext.getCurrentNoun() : thing.getStrippedBasicDescription()));
        }
        return result;
    }

    private boolean someNamedItemIsWorn() {
        return new NamedItems(gameContext).in(gameContext.getActorContainer()).stream().anyMatch(Item::isWorn);
    }
}
