package com.pdg.adventure.view.adventure;

import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.engine.InputTimeout;

class InputTimerTest {

    private record Call(String script, List<Serializable> params) {
    }

    private final List<Call> calls = new ArrayList<>();
    private final InputTimer timer = new InputTimer((script, params) -> calls.add(new Call(script, List.of(params))));

    @Test
    void arm_passesSecondsCheckboxAndToken() {
        timer.arm(new InputTimeout(5, true), 3);

        assertThat(calls).singleElement()
                         .satisfies(call -> assertThat(call.params()).containsExactly(5, true, 3));
    }

    @Test
    void disarm_passesZero() {
        timer.disarm(4);

        assertThat(calls).singleElement()
                         .satisfies(call -> assertThat(call.params()).containsExactly(0, false, 4));
    }

    @Test
    void script_listensForActivityAndSendsTheEvent() {
        timer.arm(new InputTimeout(5, false), 1);

        assertThat(calls.getFirst().script())
                .contains("'keydown'", "'input'", "'submit'", "'visibilitychange'", InputTimer.EVENT);
    }
}
