package com.pdg.adventure.server.parser;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.QuitException;

public class GenericCommandChain implements CommandChain {
    private final List<Command> commands;
    @Getter
    @Setter
    private String id;

    public GenericCommandChain() {
        commands = new ArrayList<>();
        id = UUID.randomUUID().toString();
    }

    @Override
    public void addCommand(Command aCommand) {
        commands.add(aCommand);
    }

    @Override
    public void removeCommand(Command aCommand) {
        commands.remove(aCommand);
    }

    @Override
    public List<Command> getCommands() {
        return new ArrayList<>(commands);
    }

    @Override
    public ExecutionResult execute() {
        List<String> messages = new ArrayList<>();
        boolean anyApplied = false;
        boolean exit = false;
        ExecutionResult last = new CommandExecutionResult();   // FAILURE / empty default
        ExecutionResult actionFailure = null;                  // the last command whose action, not condition, failed
        for (Command command : commands) {
            ExecutionResult fromCommand;
            try {
                fromCommand = command.execute();
            } catch (QuitException quit) {
                throw quit.after(String.join(System.lineSeparator(), messages), System.lineSeparator());
            }
            last = fromCommand;
            if (fromCommand.isActionFailed()) {
                actionFailure = fromCommand;
            }
            if (fromCommand.getExecutionState() == ExecutionResult.State.SUCCESS) {
                anyApplied = true;
                String msg = fromCommand.getResultMessage();
                if (msg != null && !msg.isBlank()) {
                    messages.add(msg);
                }
                // an EXIT counts only if it ran, so ask the result rather than the command's action list
                exit = fromCommand.isExit();
                if (exit || containsBreak(command)) {
                    break;          // stop this chain here; other chains are unaffected
                }
            }
        }
        ExecutionResult result = new CommandExecutionResult();
        if (anyApplied) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
            result.setResultMessage(String.join(System.lineSeparator(), messages));
        } else {
            result.setExecutionState(ExecutionResult.State.FAILURE);
            // A failing action tells why, even when a later command of the chain only failed its condition;
            // otherwise the last failure's text. Empty → SM8 ("I can't do that.")
            result.setResultMessage((actionFailure != null ? actionFailure : last).getResultMessage());
        }
        // Workflow I and II show a failed chain's text only when an action failed, not when a condition did
        if (!anyApplied && actionFailure != null) {
            result.setActionFailed();
        }
        if (exit) {
            result.setExit();       // the table running this chain has to stop as well
        }
        return result;
    }

    private static boolean containsBreak(Command aCommand) {
        return aCommand.getActions().stream().anyMatch(Action::isBreak);
    }
}
