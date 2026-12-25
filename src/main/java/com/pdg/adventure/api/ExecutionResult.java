package com.pdg.adventure.api;

import java.io.Serializable;

public interface ExecutionResult extends Serializable {
    enum State {
        FAILURE, SUCCESS;
    }

    State getExecutionState();

    default boolean isSuccess() {
        return getExecutionState() == State.SUCCESS;
    }

    String getResultMessage();

    void setExecutionState(State anExecutionState);

    void setResultMessage(String aResultMessage);

    boolean hasCommandMatched();

    void setCommandHasMatched();

    // true if an EXIT action ran: the table being run has to stop.
    boolean isExit();

    void setExit();

    // true if an action failed, as opposed to a command whose preconditions are unmet. Set on a command's result only.
    boolean isActionFailed();

    void setActionFailed();
}
