package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.IntegerField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.view.support.PictureGrid;

class OverlayActionEditorTest {

    private final AdventureData adventureData = new AdventureData();
    private final PictureData door = picture("door-open", "Open door");

    OverlayActionEditorTest() {
        adventureData.setPictureData(new HashMap<>());
        adventureData.getPictureData().put(door.getId(), door);
    }

    private static PictureData picture(String id, String name) {
        PictureData picture = new PictureData();
        picture.setId(id);
        picture.setName(name);
        return picture;
    }

    private static OverlayActionData overlay(int x, int y, int width, int height) {
        OverlayActionData data = new OverlayActionData();
        data.setX(x);
        data.setY(y);
        data.setWidth(width);
        data.setHeight(height);
        data.setPictureId("door-open");
        return data;
    }

    private OverlayActionEditor editorFor(OverlayActionData data) {
        OverlayActionEditor editor = new OverlayActionEditor(data, adventureData);
        editor.initialize();
        return editor;
    }

    /** The number fields in display order: x, y, width, height. */
    private static List<IntegerField> cellFields(OverlayActionEditor editor) {
        return editor.getChildren().filter(IntegerField.class::isInstance).map(IntegerField.class::cast).toList();
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<PictureData> pictures(OverlayActionEditor editor) {
        return (ComboBox<PictureData>) editor.getChildren().filter(ComboBox.class::isInstance).findFirst().orElseThrow();
    }

    @Test
    void validate_withNothingChosen_returnsFalse() {
        OverlayActionEditor editor = editorFor(new OverlayActionData());

        assertThat(editor.validate()).isFalse();
        assertThat(editor.getActionSummary()).isEqualTo("(none)");
    }

    @Test
    void aNewAction_startsOneCellWideAndHigh() {
        List<IntegerField> fields = cellFields(editorFor(new OverlayActionData()));

        assertThat(fields).extracting(IntegerField::getLabel)
                          .containsExactly("X (column, 0–19)", "Y (row, 0–19)", "Width (cells)", "Height (cells)");
        assertThat(fields.get(2).getValue()).isEqualTo(1);
        assertThat(fields.get(3).getValue()).isEqualTo(1);
    }

    @Test
    void savedValues_arePreselected_andSummarised() {
        OverlayActionEditor editor = editorFor(overlay(3, 4, 2, 5));

        assertThat(editor.validate()).isTrue();
        assertThat(editor.getActionSummary()).isEqualTo("3, 4, 2 x 5 Open door");
    }

    @Test
    void editingTheFields_writesThemToTheData() {
        OverlayActionData data = new OverlayActionData();
        OverlayActionEditor editor = editorFor(data);

        List<IntegerField> fields = cellFields(editor);
        fields.get(0).setValue(7);
        fields.get(1).setValue(2);
        fields.get(2).setValue(3);
        fields.get(3).setValue(4);
        pictures(editor).setValue(door);

        assertThat(data.getX()).isEqualTo(7);
        assertThat(data.getY()).isEqualTo(2);
        assertThat(data.getWidth()).isEqualTo(3);
        assertThat(data.getHeight()).isEqualTo(4);
        assertThat(data.getPictureId()).isEqualTo("door-open");
        assertThat(editor.validate()).isTrue();
    }

    @Test
    void validate_withACellOutsideTheGrid_returnsFalse() {
        assertThat(editorFor(overlay(PictureGrid.SIZE, 0, 1, 1)).validate()).isFalse();
    }

    @Test
    void theLargestWidthAndHeight_followTheStartCell() {
        List<IntegerField> fields = cellFields(editorFor(new OverlayActionData()));

        fields.get(0).setValue(16);
        fields.get(1).setValue(5);

        assertThat(fields.get(2).getMax()).isEqualTo(4);
        assertThat(fields.get(2).getHelperText()).isEqualTo("At most 4 from column 16");
        assertThat(fields.get(3).getMax()).isEqualTo(15);
        assertThat(fields.get(3).getHelperText()).isEqualTo("At most 15 from row 5");
    }

    @Test
    void theLargestWidthAndHeight_followASavedStartCell() {
        List<IntegerField> fields = cellFields(editorFor(overlay(16, 5, 1, 1)));

        assertThat(fields.get(2).getMax()).isEqualTo(4);
        assertThat(fields.get(3).getMax()).isEqualTo(15);
    }

    @Test
    void movingTheStartCell_flagsAWidthThatNoLongerFits_withoutChangingIt() {
        OverlayActionData data = overlay(0, 0, 10, 1);
        OverlayActionEditor editor = editorFor(data);

        cellFields(editor).get(0).setValue(16);

        assertThat(cellFields(editor).get(2).isInvalid()).isTrue();
        assertThat(cellFields(editor).get(2).getErrorMessage()).isEqualTo("Please enter a width between 0 and 4");
        assertThat(data.getWidth()).isEqualTo(10);
        assertThat(editor.validate()).isFalse();
    }

    @Test
    void movingTheStartCellBack_clearsTheFlag() {
        OverlayActionEditor editor = editorFor(overlay(0, 0, 1, 10));
        cellFields(editor).get(1).setValue(16);

        cellFields(editor).get(1).setValue(10);

        assertThat(cellFields(editor).get(3).isInvalid()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"16,0,4,1,true", "16,0,5,1,false", "0,15,1,5,true", "0,15,1,6,false", "0,0,20,20,true",
                "0,0,0,0,true", "0,0,-1,1,false", "0,0,1,-1,false", "20,0,0,1,false"})
    void validate_keepsTheAreaOnTheGrid(int x, int y, int width, int height, boolean valid) {
        assertThat(editorFor(overlay(x, y, width, height)).validate()).isEqualTo(valid);
    }

    @Test
    void validate_withAnEmptyWidth_returnsFalse() {
        OverlayActionEditor editor = editorFor(overlay(0, 0, 1, 1));

        cellFields(editor).get(2).clear();

        assertThat(editor.validate()).isFalse();
    }
}
