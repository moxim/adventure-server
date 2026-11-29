package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.IntegerField;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.TimeActionData;

class TimeActionEditorTest {

    private final TimeActionData actionData = new TimeActionData();

    private TimeActionEditor editor() {
        TimeActionEditor editor = new TimeActionEditor(actionData);
        editor.initialize();
        return editor;
    }

    private static IntegerField secondsField(TimeActionEditor anEditor) {
        return anEditor.getChildren().filter(IntegerField.class::isInstance).map(IntegerField.class::cast)
                       .findFirst().orElseThrow();
    }

    private static Checkbox checkbox(TimeActionEditor anEditor) {
        return anEditor.getChildren().filter(Checkbox.class::isInstance).map(Checkbox.class::cast)
                       .findFirst().orElseThrow();
    }

    @Test
    void newAction_hasNoSecondsAndTheCheckboxOff_andDoesNotValidate() {
        TimeActionEditor editor = editor();

        assertThat(secondsField(editor).getValue()).isNull();
        assertThat(secondsField(editor).getLabel()).isEqualTo("Seconds");
        assertThat(checkbox(editor).getValue()).isFalse();
        assertThat(checkbox(editor).getLabel()).isEqualTo("Only while nothing has been typed");
        assertThat(editor.validate()).isFalse();
    }

    @Test
    void showsTheStoredValues() {
        actionData.setSeconds(20);
        actionData.setOnlyWhileNothingTyped(true);

        TimeActionEditor editor = editor();

        assertThat(secondsField(editor).getValue()).isEqualTo(20);
        assertThat(checkbox(editor).getValue()).isTrue();
    }

    @Test
    void editingWritesIntoTheData() {
        TimeActionEditor editor = editor();

        secondsField(editor).setValue(30);
        checkbox(editor).setValue(true);

        assertThat(actionData.getSeconds()).isEqualTo(30);
        assertThat(actionData.isOnlyWhileNothingTyped()).isTrue();
    }

    @Test
    void validate_acceptsZeroAnd999_rejectsMinus1And1000AndEmpty() {
        TimeActionEditor editor = editor();
        IntegerField seconds = secondsField(editor);

        for (int accepted : new int[] {0, 999}) {
            seconds.setValue(accepted);
            assertThat(editor.validate()).as("%d", accepted).isTrue();
            assertThat(seconds.isInvalid()).isFalse();
        }
        for (Integer rejected : new Integer[] {-1, 1000, null}) {
            seconds.setValue(rejected);
            assertThat(editor.validate()).as("%s", rejected).isFalse();
            assertThat(seconds.isInvalid()).isTrue();
            assertThat(seconds.getErrorMessage()).isEqualTo("Please enter a whole number from 0 to 999");
        }
    }

    @Test
    void summary() {
        TimeActionEditor editor = editor();
        assertThat(editor.getActionSummary()).isEqualTo("(none)");

        secondsField(editor).setValue(20);
        assertThat(editor.getActionSummary()).isEqualTo("20 s");

        checkbox(editor).setValue(true);
        assertThat(editor.getActionSummary()).isEqualTo("20 s, only while nothing typed");
    }
}
