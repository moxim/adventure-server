package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;

import java.util.function.Supplier;

import static ch.qos.logback.core.util.StringUtil.capitalizeFirstLetter;

import com.pdg.adventure.api.Containable;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.Wearable;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

/**
 * Puts a thing into a container, taking it out of the one it was in. Whether the player could pick it up does not
 * matter. The player is told only if they would notice: the
 * thing appears where they are (see {@link GameContext#playerNoticesChangeIn}). Otherwise the thing is placed all the
 * same, without a message.
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CreateAction extends AbstractAction {

    private final Containable thing;
    private final transient Supplier<Container> containerProvider;
    private final transient GameContext gameContext;

    public CreateAction(Containable aThing, Supplier<Container> aContainerProvider, GameContext aGameContext) {
        thing = aThing;
        containerProvider = aContainerProvider;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult execute() {
        Container container = containerProvider.get();
        Container previous = thing.getParentContainer();
        // A thing that is already there stays: taken out, it might not be let in again and would be lost.
        // Otherwise the new container takes it before the old one lets go: one it refuses stays where it was.
        ExecutionResult result = container.contains(thing)
                ? new CommandExecutionResult(ExecutionResult.State.SUCCESS) : container.place(thing);
        if (result.getExecutionState() == ExecutionResult.State.SUCCESS) {
            if (previous != null && previous != container) {
                previous.remove(thing);
            }
            // only what the player is given can be worn from the start
            if (thing instanceof Wearable wearable && container != gameContext.getPocket()) {
                wearable.setIsWorn(false);
            }
            if (gameContext.playerNoticesChangeIn(container)) {
                result.setResultMessage(SystemMessageKey.SM58.defaultText().formatted(
                        capitalizeFirstLetter(thing.getEnrichedShortDescription()),
                        container.getStrippedBasicDescription())
                );
            }
            thing.setParentContainer(container);
        }
        return result;
    }
}
