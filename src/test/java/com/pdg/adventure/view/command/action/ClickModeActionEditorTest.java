package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.action.ClickModeActionData;

class ClickModeActionEditorTest {

    private ClickModeActionEditor editorFor(ClickModeActionData data) {
        ClickModeActionEditor editor = new ClickModeActionEditor(data, new AdventureData());
        editor.initialize();
        return editor;
    }

    @Test
    void validate_withNoModeChosen_returnsFalse() {
        ClickModeActionEditor editor = editorFor(new ClickModeActionData());

        assertThat(editor.validate()).isFalse();
        assertThat(editor.getActionSummary()).isEqualTo("(none)");
    }

    @Test
    void aSavedMode_isPreselected_andSummarised() {
        ClickModeActionData data = new ClickModeActionData();
        data.setMode(ClickMode.OFF);
        ClickModeActionEditor editor = editorFor(data);

        assertThat(editor.validate()).isTrue();
        assertThat(editor.getActionSummary()).isEqualTo("OFF");
    }

    @Test
    void choosingAMode_writesItToTheData() {
        ClickModeActionData data = new ClickModeActionData();
        ClickModeActionEditor editor = editorFor(data);

        @SuppressWarnings("unchecked")
        ComboBox<ClickMode> modes = (ComboBox<ClickMode>) editor.getChildren()
                .filter(ComboBox.class::isInstance).findFirst().orElseThrow();
        modes.setValue(ClickMode.ON);

        assertThat(data.getMode()).isEqualTo(ClickMode.ON);
        assertThat(editor.validate()).isTrue();
    }

    @Test
    void theSelectBox_isTheFirstOneForFocus() {
        assertThat(editorFor(new ClickModeActionData()).firstSelectBox()).isPresent();
    }
}
