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
        for (Command command : commands) {
            ExecutionResult fromCommand = command.execute();
            last = fromCommand;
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
            result.setResultMessage(last.getResultMessage());  // surface last failure; empty → SM8 ("I can't do that.")
        }
        // TODO: Review needed — unlike exit, actionFailed is not passed up to the chain's result; sub-workflows read it
        //  from a command's result
        if (exit) {
            result.setExit();       // the table running this chain has to stop as well
        }
        return result;
    }

    private static boolean containsBreak(Command aCommand) {
        return aCommand.getActions().stream().anyMatch(Action::isBreak);
    }
}
