package com.pdg.adventure.view.command;

import java.util.List;
import java.util.OptionalInt;

import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;

/** Where a command goes in its table, and how the commands of one chain are reordered and removed. */
final class CommandChains {

    private CommandChains() {
    }

    /**
     * Keeps a known chain and its id; otherwise joins a chain with the same trigger or starts one. A chain's id never
     * changes because the trigger did, so the siblings sharing it are never dropped by a save. Repeatable.
     *
     * @return the id of the chain the command is in
     */
    static String put(CommandProviderData aTable, String aChainIdOrNull, CommandData aCommand) {
        CommandChainData known = aChainIdOrNull == null ? null : aTable.getAvailableCommands().get(aChainIdOrNull);
        if (known != null) {
            if (!known.getCommands().contains(aCommand)) {
                known.getCommands().add(aCommand);
            }
            return aChainIdOrNull;
        }
        if (aTable.findChainIdContaining(aCommand).isEmpty()) {
            aTable.add(aCommand);
        }
        return aTable.findChainIdContaining(aCommand).orElseThrow();
    }

    /** @return the new index; empty if there is no room in that direction or the command is not in the chain */
    static OptionalInt move(CommandChainData aChain, CommandData aCommand, int aDelta) {
        List<CommandData> commands = aChain.getCommands();
        int index = commands.indexOf(aCommand);
        int newIndex = index + aDelta;
        if (index < 0 || newIndex < 0 || newIndex >= commands.size()) {
            return OptionalInt.empty();
        }
        commands.remove(index);
        commands.add(newIndex, aCommand);
        return OptionalInt.of(newIndex);
    }

    /**
     * Drops the chain itself with its last command, so that nothing can bring an empty chain back.
     *
     * @return whether the chain is gone
     */
    static boolean remove(CommandProviderData aTable, String aChainId, CommandData aCommand) {
        CommandChainData chain = aTable.getAvailableCommands().get(aChainId);
        if (chain == null) {
            return true;
        }
        chain.getCommands().remove(aCommand);
        if (chain.getCommands().isEmpty()) {
            aTable.getAvailableCommands().remove(aChainId);
            return true;
        }
        return false;
    }
}
