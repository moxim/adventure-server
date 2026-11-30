package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.support.VariableProvider;

class TimeActionTest {

    private final VariableProvider variables = new VariableProvider();

    private int value(String aName) {
        return variables.get(aName).orElseThrow().value();
    }

    @Test
    void execute_setsBothVariables_andTellsNothing() {
        ExecutionResult result = new TimeAction(10, true, variables).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEmpty();
        assertThat(value("TIMEOUT_SECONDS")).isEqualTo(10);
        assertThat(value("TIMEOUT_START_ONLY")).isEqualTo(1);
    }

    @Test
    void execute_withTheCheckboxOff_clearsStartOnly() {
        variables.set("TIMEOUT_START_ONLY", 1);

        new TimeAction(10, false, variables).execute();

        assertThat(value("TIMEOUT_START_ONLY")).isZero();
    }

    @Test
    void execute_withZero_switchesTheTimeoutOff() {
        variables.set("TIMEOUT_SECONDS", 10);

        new TimeAction(0, false, variables).execute();

        assertThat(value("TIMEOUT_SECONDS")).isZero();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {-1, 1000})
    void execute_withAMissingOrOutOfRangeDuration_changesNothing(Integer seconds) {
        variables.set("TIMEOUT_SECONDS", 5);
        variables.set("TIMEOUT_START_ONLY", 0);

        ExecutionResult result = new TimeAction(seconds, true, variables).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(value("TIMEOUT_SECONDS")).isEqualTo(5);
        assertThat(value("TIMEOUT_START_ONLY")).isZero();
    }
}
