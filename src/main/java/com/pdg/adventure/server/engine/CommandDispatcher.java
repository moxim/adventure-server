package com.pdg.adventure.server.engine;

import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutor;
import com.pdg.adventure.server.parser.CommandLookup;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * Runs one command for whoever is acting and returns the result; a failure always says why. The words of the command
 * have to be in the game context already. Counting turns and telling the result are the caller's.
 */
public class CommandDispatcher {

    private final GameContext gameContext;

    public CommandDispatcher(GameContext aGameContext) {
        gameContext = aGameContext;
    }

    public ExecutionResult dispatch(GenericCommandDescription aCommand) {
        Item actor = gameContext.getActor();
        ExecutionResult result = actor == null ? forThePlayer(aCommand) : forTheActor(actor, aCommand);
        if (result.getExecutionState() == ExecutionResult.State.FAILURE
            && (result.getResultMessage() == null || result.getResultMessage().isBlank())) {
            result.setResultMessage(SystemMessageKey.SM8.defaultText());
        }
        return result;
    }

    /**
     * Re-reads the current location and pocket every time, because an earlier command of the same sequence (e.g. "go
     * north") may have moved the player.
     */
    private ExecutionResult forThePlayer(GenericCommandDescription aCommand) {
        // Check commands that are possible because of the players inventory or the current location.
        CommandExecutor commandExecutor = new CommandExecutor(gameContext.getPocket(),
                                                              gameContext.getCurrentLocation(),
                                                              gameContext.getItemInTurn());
        ExecutionResult result = commandExecutor.execute(aCommand);

        // Nothing local handled this verb - fall back to the workflow Responses (inventory, quit,
        // help, and any the author added).
        if (result.getExecutionState() == ExecutionResult.State.FAILURE &&
            result.getResultMessage().equals(SystemMessageKey.SM8.defaultText())) {
            result = gameContext.respondTo(aCommand);
        }
        return result;
    }

    private ExecutionResult forTheActor(Item aCharacter, GenericCommandDescription aCommand) {
        var orders = aCharacter.getOrders().getAvailableCommands();
        CommandChain chain = gameContext.getItemInTurn() == null ? CommandLookup.find(orders, aCommand)
                                                                 : CommandLookup.findForItemInTurn(orders, aCommand);
        return chain == null ? new CommandExecutionResult() : chain.execute();
    }
}
