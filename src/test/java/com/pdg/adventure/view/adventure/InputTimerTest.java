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
    void arm_passesSecondsCheckboxTokenAndEventName() {
        timer.arm(new InputTimeout(5, true), 3);

        assertThat(calls).singleElement()
                         .satisfies(call -> assertThat(call.params()).containsExactly(5, true, 3, InputTimer.EVENT));
    }

    @Test
    void disarm_passesZero() {
        timer.arm(new InputTimeout(5, true), 3);

        timer.disarm(4);

        assertThat(calls.getLast().params()).containsExactly(0, false, 4, InputTimer.EVENT);
    }

    @Test
    void disarm_sendsNothing_whileNothingIsArmed() {
        timer.disarm(1);
        timer.arm(new InputTimeout(5, true), 2);
        timer.disarm(3);

        timer.disarm(4);

        assertThat(calls).hasSize(2);
    }

    @Test
    void script_listensForActivityAndTakesTheEventNameAsParameter() {
        timer.arm(new InputTimeout(5, false), 1);

        assertThat(calls.getFirst().script())
                .contains("'keydown'", "'input'", "'submit'", "'visibilitychange'")
                .doesNotContain(InputTimer.EVENT);
    }
}
