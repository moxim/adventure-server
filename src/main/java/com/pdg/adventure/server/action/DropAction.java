package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.engine.ContainerSupplier;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class DropAction extends AbstractAction {

    @Getter
    private final Item item;
    private final transient ContainerSupplier containerProvider;

    public DropAction(Item anItem, ContainerSupplier aContainerProvider) {
        item = anItem;
        containerProvider = aContainerProvider;
    }

    @Override
    public ExecutionResult execute() {
        Container place = containerProvider.get();
        if (place == null) { // a character that is nowhere
            return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM8.defaultText());
        }
        ExecutionResult result = new MoveItemAction(item, place).execute();
        if (result.getExecutionState() == ExecutionResult.State.SUCCESS) { // a refused item stays carried, and worn
            item.setIsWorn(false);
            result.setResultMessage(SystemMessageKey.SM39.defaultText().formatted(item.getStrippedBasicDescription()));
        }
        return result;
    }
}
