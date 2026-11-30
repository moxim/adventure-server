package com.pdg.adventure.view.command.condition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.condition.TimeoutConditionData;

class TimeoutConditionEditorTest {

    @Test
    void hasNothingToConfigure_soItValidates() {
        TimeoutConditionEditor editor = new TimeoutConditionEditor(new TimeoutConditionData());
        editor.initialize();

        assertThat(editor.validate()).isTrue();
        assertThat(editor.getConditionSummary()).isEqualTo("timeout");
        assertThat(editor.getChildren().count()).isPositive();
    }
}
