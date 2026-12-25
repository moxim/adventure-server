package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.textfield.IntegerField;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.view.support.PictureGrid;

class ClickedConditionEditorTest {

    private static final int LAST = PictureGrid.SIZE - 1;

    private static ClickedConditionEditor editorFor(Integer x0, Integer y0, Integer x1, Integer y1) {
        ClickedConditionData data = new ClickedConditionData();
        data.setX0(x0);
        data.setY0(y0);
        data.setX1(x1);
        data.setY1(y1);
        ClickedConditionEditor editor = new ClickedConditionEditor(data);
        editor.initialize();
        return editor;
    }

    private static ClickedConditionEditor emptyEditor() {
        return editorFor(null, null, null, null);
    }

    private static List<IntegerField> fields(ClickedConditionEditor editor) {
        return editor.getChildren().filter(IntegerField.class::isInstance).map(IntegerField.class::cast).toList();
    }

    @Test
    void initialize_buildsFourRequiredFieldsWithTheGridLabels() {
        List<IntegerField> fields = fields(emptyEditor());

        assertThat(fields).extracting(IntegerField::getLabel)
                          .containsExactly("X0 (first column, 0–" + LAST + ")", "Y0 (first row, 0–" + LAST + ")",
                                           "X1 (last column, 0–" + LAST + ")", "Y1 (last row, 0–" + LAST + ")");
        assertThat(fields).allSatisfy(field -> assertThat(field.isRequiredIndicatorVisible()).isTrue());
    }

    @Test
    void initialize_loadsTheValuesFromTheData() {
        assertThat(fields(editorFor(3, 4, 6, 8))).extracting(IntegerField::getValue).containsExactly(3, 4, 6, 8);
    }

    @Test
    void aSingleStoredCell_isShownAsBothCorners_andKeepsItsSecondCornerWhenTheFirstMoves() {
        ClickedConditionEditor editor = editorFor(3, 4, null, null);
        List<IntegerField> fields = fields(editor);
        assertThat(fields).extracting(IntegerField::getValue).containsExactly(3, 4, 3, 4);

        fields.get(0).setValue(1);
        fields.get(1).setValue(2);

        assertThat(editor.getConditionData().getX1()).isEqualTo(3);
        assertThat(editor.getConditionData().getY1()).isEqualTo(4);
    }

    @Test
    void editingTheFields_writesBackToTheData() {
        ClickedConditionEditor editor = emptyEditor();
        List<IntegerField> fields = fields(editor);

        fields.get(0).setValue(7);
        fields.get(1).setValue(9);
        fields.get(2).setValue(10);
        fields.get(3).setValue(12);

        assertThat(editor.getConditionData().getX0()).isEqualTo(7);
        assertThat(editor.getConditionData().getY0()).isEqualTo(9);
        assertThat(editor.getConditionData().getX1()).isEqualTo(10);
        assertThat(editor.getConditionData().getY1()).isEqualTo(12);
    }

    @Test
    void validate_withAnEmptyField_returnsFalse() {
        assertThat(emptyEditor().validate()).isFalse();
        for (int i = 0; i < 4; i++) {
            ClickedConditionEditor editor = editorFor(3, 4, 6, 8);
            fields(editor).get(i).clear();
            assertThat(editor.validate()).isFalse();
        }
    }

    @Test
    void validate_acceptsASingleCellAndTheWholeGrid() {
        assertThat(editorFor(0, 0, 0, 0).validate()).isTrue();
        assertThat(editorFor(LAST, LAST, LAST, LAST).validate()).isTrue();
        assertThat(editorFor(0, 0, LAST, LAST).validate()).isTrue();
    }

    @Test
    void validate_rejectsValuesOutsideTheGrid() {
        assertThat(editorFor(-1, 4, 6, 8).validate()).isFalse();
        assertThat(editorFor(3, -1, 6, 8).validate()).isFalse();
        assertThat(editorFor(3, 4, PictureGrid.SIZE, 8).validate()).isFalse();
        assertThat(editorFor(3, 4, 6, PictureGrid.SIZE).validate()).isFalse();
    }

    @Test
    void validate_rejectsALastColumnOrRowBeforeTheFirst_andMarksOnlyThatField() {
        ClickedConditionEditor columns = editorFor(6, 4, 3, 8);
        assertThat(columns.validate()).isFalse();
        assertThat(fields(columns)).extracting(IntegerField::isInvalid).containsExactly(false, false, true, false);
        assertThat(fields(columns).get(2).getErrorMessage())
                .isEqualTo("Please enter a last column between 6 and " + LAST);

        ClickedConditionEditor rows = editorFor(3, 8, 6, 4);
        assertThat(rows.validate()).isFalse();
        assertThat(fields(rows)).extracting(IntegerField::isInvalid).containsExactly(false, false, false, true);
    }

    @Test
    void getConditionSummary_isNoneUntilAllAreFilled_thenShowsTheArea() {
        assertThat(emptyEditor().getConditionSummary()).isEqualTo("(none)");
        ClickedConditionEditor editor = editorFor(3, 4, 6, 8);
        assertThat(editor.getConditionSummary()).isEqualTo("clicked 3, 4, 6, 8");

        fields(editor).get(3).clear();

        assertThat(editor.getConditionSummary()).isEqualTo("(none)");
    }
}
