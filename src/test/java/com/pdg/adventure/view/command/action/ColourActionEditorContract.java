package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Input;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** What the Ink and the Paper editor have in common; the subclasses supply the editor and its stored colour. */
abstract class ColourActionEditorContract {

    static final String ERROR = "Pick a colour or enter one like #1A2B3C";

    /** An initialized editor whose data holds the given colour. */
    abstract AbstractColourActionEditor<?> editorFor(String aStoredColour);

    /** The colour in the data of the last editor. */
    abstract String storedColour();

    static Stream<Component> all(Component aComponent) {
        return Stream.concat(Stream.of(aComponent),
                             aComponent.getChildren().flatMap(ColourActionEditorContract::all));
    }

    static <T extends Component> T find(Component aParent, Class<T> aType) {
        return all(aParent).filter(aType::isInstance).map(aType::cast).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    static ComboBox<String> field(Component anEditor) {
        return find(anEditor, ComboBox.class);
    }

    @Test
    void withoutAColour_isInvalid() {
        AbstractColourActionEditor<?> editor = editorFor(null);

        assertThat(editor.validate()).isFalse();
        assertThat(field(editor).getErrorMessage()).isEqualTo(ERROR);
        assertThat(editor.getActionSummary()).isEqualTo("(none)");
    }

    @Test
    void aSavedColour_isShown() {
        assertThat(field(editorFor("#FF0000")).getValue()).isEqualTo("Red");
        assertThat(field(editorFor("#1A2B3C")).getValue()).isEqualTo("#1A2B3C");
        assertThat(field(editorFor("DEFAULT")).getValue()).isEqualTo("Default");
        assertThat(editorFor("#FF0000").validate()).isTrue();
        assertThat(editorFor("#FF0000").getActionSummary()).isEqualTo("Red");
    }

    @Test
    void theField_offersDefaultAndTheEightNames() {
        assertThat(field(editorFor(null)).getListDataView().getItems())
                .containsExactly("Default", "Black", "Blue", "Red", "Magenta", "Green", "Cyan", "Yellow", "White");
    }

    @Test
    void choosingAName_storesTheHexValue() {
        AbstractColourActionEditor<?> editor = editorFor(null);

        field(editor).setValue("Red");
        assertThat(storedColour()).isEqualTo("#FF0000");
        assertThat(editor.validate()).isTrue();

        field(editor).setValue("Default");
        assertThat(storedColour()).isEqualTo("DEFAULT");
        assertThat(editor.validate()).isTrue();
    }

    @Test
    void enteringHex_isNormalised() {
        AbstractColourActionEditor<?> editor = editorFor(null);

        editor.enterColour("1a2b3c");

        assertThat(storedColour()).isEqualTo("#1A2B3C");
        assertThat(field(editor).getValue()).isEqualTo("#1A2B3C");
        assertThat(editor.validate()).isTrue();
    }

    @Test
    void enteringDefault_inAnyCase_goesBackToDefault() {
        AbstractColourActionEditor<?> editor = editorFor("#FF0000");

        editor.enterColour("default");

        assertThat(storedColour()).isEqualTo("DEFAULT");
        assertThat(field(editor).getValue()).isEqualTo("Default");
    }

    @Test
    void aWrongEntry_replacesNothingSilently() {
        AbstractColourActionEditor<?> editor = editorFor("#FF0000");

        editor.enterColour("rainbow");

        assertThat(editor.validate()).isFalse();
        assertThat(storedColour()).isNull();
        assertThat(field(editor).isInvalid()).isTrue();
        assertThat(field(editor).getErrorMessage()).isEqualTo(ERROR);
    }

    @Test
    void theSwatch_fillsTheField() {
        AbstractColourActionEditor<?> editor = editorFor("#FF0000");
        Input swatch = find(editor, Input.class);
        assertThat(swatch.getType()).isEqualTo("color");
        assertThat(swatch.getValue()).isEqualToIgnoringCase("#FF0000");

        swatch.setValue("#c84b31");

        assertThat(storedColour()).isEqualTo("#C84B31");
        assertThat(field(editor).getValue()).isEqualTo("#C84B31");
    }

    @Test
    void theSwatch_followsTheField() {
        AbstractColourActionEditor<?> editor = editorFor(null);

        field(editor).setValue("Blue");

        assertThat(find(editor, Input.class).getValue()).isEqualToIgnoringCase("#0000FF");
        assertThat(storedColour()).isEqualTo("#0000FF");
    }

    @Test
    void theColourField_isTheFirstOneForFocus() {
        assertThat(editorFor(null).firstSelectBox()).isPresent();
    }
}
