package com.pdg.adventure.api;

import java.util.List;

public interface Command extends Ided {

    CommandDescription getDescription();

    ExecutionResult execute();

    void addPreCondition(PreCondition aCondition);

    void addAction(Action anAction);

    List<PreCondition> getPreconditions();

    List<Action> getActions();

    /** Whether a BREAK is among the actions: once this command has succeeded, no later one with its words runs. */
    default boolean containsBreak() {
        return getActions().stream().anyMatch(Action::isBreak);
    }
}
