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
        ExecutionResult last = new CommandExecutionResult();   // FAILURE / empty default
        ExecutionResult actionFailure = null;                  // the last command whose action, not condition, failed
        for (Command command : commands) {
            last = execute(command, messages);
            if (last.isActionFailed()) {
                actionFailure = last;
            }
            if (last.getExecutionState() == ExecutionResult.State.SUCCESS) {
                anyApplied = true;
                addText(messages, last.getResultMessage());
                if (endsChain(command, last)) {
                    break;          // stop this chain here; other chains are unaffected
                }
            }
        }
        // an EXIT ends the loop, so only the last result can carry it
        return anyApplied ? success(messages, last.isExit()) : failure(last, actionFailure);
    }

    /** Runs the command; if it ends the game, the texts of the commands before it go along. */
    private static ExecutionResult execute(Command aCommand, List<String> someTextsBefore) {
        try {
            return aCommand.execute();
        } catch (QuitException quit) {
            throw quit.after(String.join(System.lineSeparator(), someTextsBefore), System.lineSeparator());
        }
    }

    private static void addText(List<String> someTexts, String aText) {
        if (aText != null && !aText.isBlank()) {
            someTexts.add(aText);
        }
    }

    private static ExecutionResult success(List<String> someTexts, boolean isExit) {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS,
                                                            String.join(System.lineSeparator(), someTexts));
        if (isExit) {
            result.setExit();       // the table running this chain has to stop as well
        }
        return result;
    }

    /**
     * No command applied. A failing action tells why, even when a later command of the chain only failed its
     * condition; otherwise it is the last failure's text. Empty → SM8 ("I can't do that.")
     */
    private static ExecutionResult failure(ExecutionResult aLastResult, ExecutionResult anActionFailure) {
        if (anActionFailure == null) {
            return new CommandExecutionResult(ExecutionResult.State.FAILURE, aLastResult.getResultMessage());
        }
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.FAILURE,
                                                            anActionFailure.getResultMessage());
        // Workflow I and II show a failed chain's text only when an action failed, not when a condition did
        result.setActionFailed();
        return result;
    }

    /** An EXIT counts only if it ran, so the result is asked and not the command's action list. */
    private static boolean endsChain(Command aCommand, ExecutionResult aResult) {
        return aResult.isExit() || containsBreak(aCommand);
    }

    private static boolean containsBreak(Command aCommand) {
        return aCommand.getActions().stream().anyMatch(Action::isBreak);
    }
}
