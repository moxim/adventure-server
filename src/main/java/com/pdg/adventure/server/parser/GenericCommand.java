package com.pdg.adventure.server.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.pdg.adventure.api.*;
import com.pdg.adventure.server.exception.QuitException;

public class GenericCommand implements Command {
    private final CommandDescription commandDescription;
    private final List<PreCondition> preConditions;
    private final List<Action> actions;
    private String id;

    public GenericCommand(CommandDescription aCommandDescription) {
        commandDescription = aCommandDescription;
        preConditions = new ArrayList<>();
        actions = new ArrayList<>();
        id = UUID.randomUUID().toString();
    }

    /** Convenience: seed the command with its first action (sugar, not a privileged action). */
    public GenericCommand(CommandDescription aCommandDescription, Action anAction) {
        this(aCommandDescription);
        if (anAction != null) {
            actions.add(anAction);
        }
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void setId(String anId) {
        id = anId;
    }

    @Override
    public List<PreCondition> getPreconditions() {
        return preConditions;
    }

    @Override
    public List<Action> getActions() {
        return actions;
    }

    @Override
    public CommandDescription getDescription() {
        return commandDescription;
    }

    @Override
    public ExecutionResult execute() {
        ExecutionResult result = checkPreconditions();
        if (result.getExecutionState() != ExecutionResult.State.SUCCESS) {
            return result;                 // preconditions unmet → command does not apply
        }
        preConditions.forEach(PreCondition::commandApplied);
        ActionTexts texts = new ActionTexts();
        for (Action action : actions) {
            ExecutionResult fromAction = execute(action, texts);
            if (fromAction.getExecutionState() == ExecutionResult.State.FAILURE) {
                setExecutionResult(result, fromAction);
                result.setActionFailed();
                return result;             // a failing action fails the whole command
            }
            texts.add(action, fromAction.getResultMessage());
            if (action.isExit()) {
                result.setExit();          // leave the table, not only this command's action list
            }
            if (action.isExit() || action.isBreak()) {
                break;                     // no later action of this command
            }
        }
        result.setResultMessage(texts.joined());
        return result;                     // SUCCESS, all action messages joined
    }

    /** Runs the action; if it ends the game, the texts of the actions before it go along. */
    private static ExecutionResult execute(Action anAction, ActionTexts someTextsBefore) {
        try {
            return anAction.execute();
        } catch (QuitException quit) {
            throw quit.after(someTextsBefore.joined(), someTextsBefore.separator());
        }
    }

    /** The texts of a command's actions, each on a line of its own unless the one before it continues the line. */
    private static final class ActionTexts {
        private final StringBuilder texts = new StringBuilder();
        private boolean lastContinuesLine;

        private void add(Action anAction, String aText) {
            if (!saysSomething(anAction, aText)) {
                return;
            }
            if (!texts.isEmpty()) {
                texts.append(separator());
            }
            texts.append(aText);
            lastContinuesLine = anAction.continuesLine();
        }

        /** A text that continues the line may be just a space, which is what separates it from the next one. */
        private static boolean saysSomething(Action anAction, String aText) {
            return aText != null && (!aText.isBlank() || (anAction.continuesLine() && !aText.isEmpty()));
        }

        /** What goes between the last text and the next one. */
        private String separator() {
            return lastContinuesLine ? "" : System.lineSeparator();
        }

        private String joined() {
            return texts.toString();
        }
    }

    private ExecutionResult checkPreconditions() {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        for (PreCondition condition : preConditions) {
            ExecutionResult tmp = condition.check();
            if (tmp.getExecutionState() == ExecutionResult.State.FAILURE) {
                setExecutionResult(result, tmp);
                break; // stop at first failing precondition
            }
        }
        return result;
    }

    private void setExecutionResult(ExecutionResult aTarget, ExecutionResult aResult) {
        aTarget.setExecutionState(aResult.getExecutionState());
        aTarget.setResultMessage(aResult.getResultMessage());
    }

    @Override
    public void addPreCondition(PreCondition aCondition) {
        preConditions.add(aCondition);
    }

    @Override
    public void addAction(Action anAction) {
        actions.add(anAction);
    }

    @Override
    public boolean equals(Object aO) {
        if (this == aO) return true;
        if (!(aO instanceof GenericCommand aCommand)) return false;
        return id.equals(aCommand.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    public String toString() {
        return commandDescription.getDescription() + (actions.isEmpty() ? "" : actions.toString());
    }
}
