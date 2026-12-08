package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

@Getter
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MoveItemAction extends AbstractAction {

    private final Item target;
    private final Container destination;

    public MoveItemAction(Item aTarget, Container aDestination) {
        target = aTarget;
        destination = aDestination;
    }

    @Override
    public ExecutionResult execute() {
        if (destination.getSize() >= destination.getMaxSize()) {
            return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM54.defaultText().formatted(
                    destination.getStrippedBasicDescription()));
        }
        Container parentContainer = target.getParentContainer();
        if (parentContainer == destination) {
            return moved(new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        }
        // The destination takes the item first: one it refuses stays where it is.
        ExecutionResult result = destination.add(target);
        if (result.getExecutionState() != ExecutionResult.State.SUCCESS) {
            return result;
        }
        if (parentContainer != null) {
            if (parentContainer.remove(target).getExecutionState() != ExecutionResult.State.SUCCESS) {
                destination.remove(target);
                target.setParentContainer(parentContainer);
                return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM55.defaultText()
                        .formatted(destination.getStrippedBasicDescription()));
            }
            target.setParentContainer(destination); // removing it from the old container cleared this
        }
        return moved(result);
    }

    private ExecutionResult moved(ExecutionResult aResult) {
        aResult.setResultMessage(SystemMessageKey.SM56.defaultText().formatted(target.getStrippedBasicDescription(),
                                                                               destination.getStrippedBasicDescription()));
        return aResult;
    }
}
