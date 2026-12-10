package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.CallActionData;

class CallActionEditorTest {

    private AdventureData adventureData;
    private SubWorkflowData wizardMoves;
    private CallActionData callActionData;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        wizardMoves = table("table-1", "wizard moves");
        table("table-2", "Dragon sleeps");
        callActionData = new CallActionData();
    }

    private SubWorkflowData table(String anId, String aName) {
        SubWorkflowData table = new SubWorkflowData();
        table.setId(anId);
        table.setName(aName);
        adventureData.getWorkflowData().getSubWorkflows().add(table);
        return table;
    }

    private CallActionEditor editor() {
        CallActionEditor editor = new CallActionEditor(callActionData, adventureData);
        editor.initialize();
        return editor;
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<SubWorkflowData> tableBox(CallActionEditor anEditor) {
        return (ComboBox<SubWorkflowData>) anEditor.firstSelectBox().orElseThrow();
    }

    @Test
    void theTablesAreOfferedSortedByNameIgnoringCase() {
        ComboBox<SubWorkflowData> box = tableBox(editor());

        assertThat(box.getLabel()).isEqualTo("Sub-workflow");
        assertThat(box.isRequired()).isTrue();
        assertThat(box.getListDataView().getItems()).extracting(SubWorkflowData::getName)
                                                   .containsExactly("Dragon sleeps", "wizard moves");
    }

    @Test
    void preselectsTheStoredTable() {
        callActionData.setSubWorkflowId("table-1");

        CallActionEditor editor = editor();

        assertThat(tableBox(editor).getValue()).isSameAs(wizardMoves);
        assertThat(editor.getActionSummary()).isEqualTo("wizard moves");
        assertThat(editor.validate()).isTrue();
        assertThat(tableBox(editor).isInvalid()).isFalse();
    }

    @Test
    void withoutATable_isInvalid_andSummarisesAsNone() {
        CallActionEditor editor = editor();

        assertThat(editor.validate()).isFalse();
        assertThat(tableBox(editor).isInvalid()).isTrue();
        assertThat(editor.getActionSummary()).isEqualTo("(none)");
    }

    @Test
    void aTableThatNoLongerExists_isInvalid_andKeptInTheData() {
        callActionData.setSubWorkflowId("gone");

        CallActionEditor editor = editor();

        assertThat(editor.validate()).isFalse();
        assertThat(editor.getActionSummary()).isEqualTo("(none)");
        assertThat(callActionData.getSubWorkflowId()).isEqualTo("gone");
    }

    @Test
    void choosingAndClearingATable_updatesTheActionData() {
        CallActionEditor editor = editor();

        tableBox(editor).setValue(wizardMoves);
        assertThat(callActionData.getSubWorkflowId()).isEqualTo("table-1");

        tableBox(editor).clear();
        assertThat(callActionData.getSubWorkflowId()).isNull();
    }
}
