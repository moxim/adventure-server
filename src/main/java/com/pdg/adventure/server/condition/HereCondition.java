package com.pdg.adventure.server.condition;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.server.engine.NamedItems;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class HereCondition extends AbstractCondition {

    /** The fixed item; null when it is whichever one the player typed. */
    @Getter
    private final Item thing;
    private final transient GameContext gameContext;

    public HereCondition(Item aThing, GameContext aGameContext) {
        thing = aThing;
        gameContext = aGameContext;
    }

    /** A condition on the item the player typed. */
    public static HereCondition typedItem(GameContext aGameContext) {
        return new HereCondition(null, aGameContext);
    }

    public boolean isTypedItem() {
        return thing == null;
    }

    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (isWhereTheActorIs()) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        } else {
            result.setExecutionState(ExecutionResult.State.FAILURE);
            result.setResultMessage(SystemMessageKey.SM26.defaultText().formatted(isTypedItem() ? gameContext.getCurrentNoun() : thing.getShownNoun()));
        }
        return result;
    }

    private boolean isWhereTheActorIs() {
        if (isTypedItem()) {
            return !new NamedItems(gameContext).in(gameContext.getActorPlace()).isEmpty();
        }
        if (gameContext.getActor() == null) {
            return gameContext.getCurrentLocation().contains(thing);
        }
        Container place = gameContext.getActorPlace();
        return place != null && place.contains(thing);
    }
}
