package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;

class ConditionListEditorTest {

    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        adventureData.setId("test-adventure");
        adventureData.setLocationData(new HashMap<>());
        adventureData.setPlayerPocket(new ItemContainerData("pocket"));
    }

    /** The current UI is thread-bound and would otherwise leak into the test classes that run after this one. */
    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void constructor_buildsUI() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        assertThat(editor.getChildren().count()).isGreaterThan(0);
    }

    @Test
    void setConditions_withNullList_doesNotThrow() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(null);
        assertThat(editor.getConditions()).isEmpty();
    }

    @Test
    void setConditions_withEmptyList_producesNoRows() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(new ArrayList<>());
        assertThat(editor.getConditions()).isEmpty();
    }

    @Test
    void setConditions_withLeafCondition_producesOneRow() {
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("item-1");

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried));

        List<PreConditionData> result = editor.getConditions();
        assertThat(result).hasSize(1);
        assertThat(result.getFirst()).isInstanceOf(CarriedConditionData.class);
    }

    @Test
    void setConditions_withNotConditionData_producesNegatedRow() {
        CarriedConditionData leaf = new CarriedConditionData();
        leaf.setThingId("item-1");
        NotConditionData not = new NotConditionData();
        not.setPreCondition(leaf);

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(not));

        List<PreConditionData> result = editor.getConditions();
        assertThat(result).hasSize(1);
        assertThat(result.getFirst()).isInstanceOf(NotConditionData.class);
        assertThat(((NotConditionData) result.getFirst()).getPreCondition()).isInstanceOf(CarriedConditionData.class);
    }

    @Test
    void getConditions_afterSetConditions_roundTripsLeafData() {
        CarriedConditionData carried = new CarriedConditionData();
        carried.setId("round-trip-id");
        carried.setThingId("sword");

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried));

        List<PreConditionData> result = editor.getConditions();
        assertThat(result).hasSize(1);
        CarriedConditionData retrieved = (CarriedConditionData) result.getFirst();
        assertThat(retrieved.getId()).isEqualTo("round-trip-id");
        assertThat(retrieved.getThingId()).isEqualTo("sword");
    }

    @Test
    void moveDown_onFirstRow_reordersConditions() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried("first"), carried("second")));

        clickButton(rowsOf(editor).getFirst(), "Down");

        List<PreConditionData> result = editor.getConditions();
        assertThat(((CarriedConditionData) result.get(0)).getThingId()).isEqualTo("second");
        assertThat(((CarriedConditionData) result.get(1)).getThingId()).isEqualTo("first");
    }

    @Test
    void moveUp_onSecondRow_reordersConditions() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried("first"), carried("second")));

        clickButton(rowsOf(editor).get(1), "Up");

        List<PreConditionData> result = editor.getConditions();
        assertThat(((CarriedConditionData) result.get(0)).getThingId()).isEqualTo("second");
        assertThat(((CarriedConditionData) result.get(1)).getThingId()).isEqualTo("first");
    }

    @Test
    void moveUp_onFirstRow_isNoOp() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried("first"), carried("second")));

        clickButton(rowsOf(editor).getFirst(), "Up");

        List<PreConditionData> result = editor.getConditions();
        assertThat(((CarriedConditionData) result.get(0)).getThingId()).isEqualTo("first");
        assertThat(((CarriedConditionData) result.get(1)).getThingId()).isEqualTo("second");
    }

    @Test
    void upAndDown_areGreyedOutAtTheEnds_alsoAfterAMoveAndARemoval() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(carried("item"), carried("item"), carried("item")));
        assertThat(movesOf(editor)).containsExactly("Down", "Up Down", "Up");

        ConditionRow first = rowsOf(editor).getFirst();
        button(first, "Down").click();
        assertThat(rowsOf(editor).get(1)).isSameAs(first);
        assertThat(movesOf(editor)).containsExactly("Down", "Up Down", "Up");

        button(rowsOf(editor).getLast(), "Remove").click();
        assertThat(movesOf(editor)).containsExactly("Down", "Up");

        button(rowsOf(editor).getLast(), "Remove").click();
        assertThat(movesOf(editor)).containsExactly("");
    }

    /** The enabled ones of Up and Down, for each row. */
    private List<String> movesOf(ConditionListEditor anEditor) {
        return rowsOf(anEditor).stream()
                               .map(row -> Stream.of("Up", "Down").filter(text -> button(row, text).isEnabled())
                                                 .collect(Collectors.joining(" ")))
                               .toList();
    }

    private static Button button(Component aParent, String aText) {
        return buttonsIn(aParent).filter(button -> aText.equals(button.getText())).findFirst().orElseThrow();
    }

    private static Stream<Button> buttonsIn(Component aParent) {
        return aParent.getChildren().flatMap(child -> child instanceof Button button ? Stream.of(button)
                                                                                     : buttonsIn(child));
    }

    private CarriedConditionData carried(String itemId) {
        CarriedConditionData data = new CarriedConditionData();
        data.setThingId(itemId);
        return data;
    }

    private List<ConditionRow> rowsOf(ConditionListEditor editor) {
        return editor.getChildren()
                .filter(c -> c instanceof VerticalLayout)
                .findFirst()
                .map(rowsLayout -> rowsLayout.getChildren()
                        .filter(c -> c instanceof ConditionRow)
                        .map(c -> (ConditionRow) c)
                        .toList())
                .orElseThrow();
    }

    // ConditionRow (Details) -> Div -> HorizontalLayout(controls) -> Button
    private void clickButton(ConditionRow row, String text) {
        row.getChildren()
                .filter(c -> c instanceof Div)
                .findFirst()
                .flatMap(div -> ((Div) div).getChildren()
                        .filter(c -> c instanceof HorizontalLayout)
                        .findFirst())
                .flatMap(hl -> ((HorizontalLayout) hl).getChildren()
                        .filter(c -> c instanceof Button)
                        .map(c -> (Button) c)
                        .filter(b -> text.equals(b.getText()))
                        .findFirst())
                .orElseThrow()
                .click();
    }

    @Test
    void editingACondition_leavesTheGivenConditionAsItWas() {
        ItemData sword = new ItemData();
        sword.setId("sword-1");
        adventureData.getPlayerPocket().setItems(new ArrayList<>(List.of(sword)));
        CarriedConditionData stored = carried("other-item");
        stored.setId("stored-id");

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(stored));
        setFirstEditorField(rowsOf(editor).getFirst(), sword);

        assertThat(stored.getThingId()).isEqualTo("other-item");
        CarriedConditionData edited = (CarriedConditionData) editor.getConditions().getFirst();
        assertThat(edited.getThingId()).isEqualTo("sword-1");
        assertThat(edited.getId()).isEqualTo("stored-id");
    }

    @Test
    void editingANegatedCondition_leavesTheGivenConditionAsItWas() {
        ItemData sword = new ItemData();
        sword.setId("sword-1");
        adventureData.getPlayerPocket().setItems(new ArrayList<>(List.of(sword)));
        CarriedConditionData leaf = carried("other-item");
        NotConditionData stored = new NotConditionData();
        stored.setPreCondition(leaf);

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(stored));
        setFirstEditorField(rowsOf(editor).getFirst(), sword);

        assertThat(leaf.getThingId()).isEqualTo("other-item");
        assertThat(stored.getPreCondition()).isSameAs(leaf);
    }

    @Test
    void editingLeafField_updatesRowSummaryLive() {
        ItemData sword = new ItemData();
        sword.setId("sword-1");
        DescriptionData desc = new DescriptionData();
        desc.setShortDescription("Sword");
        sword.setDescriptionData(desc);
        List<ItemData> pocketItems = new ArrayList<>();
        pocketItems.add(sword);
        adventureData.getPlayerPocket().setItems(pocketItems);

        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(new CarriedConditionData()));
        ConditionRow row = rowsOf(editor).getFirst();
        assertThat(row.getSummaryText()).isEqualTo("Carried: (none)");

        // Simulate the user picking an item in the editor's combo box — no manual refresh.
        setFirstEditorField(row, sword);

        assertThat(row.getSummaryText()).isEqualTo("Carried: Sword");
    }

    // ConditionRow (Details) -> Div -> ConditionEditorComponent -> first HasValue field
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void setFirstEditorField(ConditionRow row, Object value) {
        ConditionEditorComponent editor = row.getChildren()
                .filter(c -> c instanceof Div).findFirst()
                .flatMap(div -> ((Div) div).getChildren()
                        .filter(c -> c instanceof ConditionEditorComponent).findFirst())
                .map(c -> (ConditionEditorComponent) c)
                .orElseThrow();
        HasValue field = (HasValue) editor.getChildren()
                .filter(c -> c instanceof HasValue && !(c instanceof com.vaadin.flow.component.checkbox.Checkbox))
                .findFirst()
                .orElseThrow();
        field.setValue(value);
    }

    @Test
    void addingAConditionFromTheSelector_focusesItsFirstSelectBoxAndScrollsItIntoView() {
        UI ui = attachedUi();
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Carried (item in inventory)");

        Component selectBox = firstSelectBoxOf(rowsOf(editor).getFirst());
        assertThat(pendingCallsFor(ui, selectBox)).anyMatch(call -> call.contains("focus"))
                                                  .anyMatch(call -> call.contains("scrollIntoView"));
    }

    @Test
    void loadingExistingConditions_doesNotMoveTheFocus() {
        UI ui = attachedUi();
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        ui.add(editor);

        editor.setConditions(List.of(new CarriedConditionData()));

        Component selectBox = firstSelectBoxOf(rowsOf(editor).getFirst());
        assertThat(pendingCallsFor(ui, selectBox)).noneMatch(call -> call.contains("focus")
                                                                     || call.contains("scrollIntoView"));
    }

    @Test
    void addingAConditionWithoutSelectBox_doesNotFail() {
        UI ui = attachedUi();
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Chance (1-100)");

        assertThat(rowsOf(editor)).hasSize(1);
    }

    @Test
    void addingACondition_doesNotMarkItsEmptyFieldsInvalid() {
        UI ui = attachedUi();
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Carried (item in inventory)");

        assertThat(((ComboBox<?>) firstSelectBoxOf(rowsOf(editor).getFirst())).isInvalid()).isFalse();
    }

    @Test
    void validate_marksTheInvalidFieldsOfEveryCondition_notOnlyOfTheFirstInvalidOne() {
        ConditionListEditor editor = new ConditionListEditor(adventureData);
        editor.setConditions(List.of(new CarriedConditionData(), new CarriedConditionData()));

        boolean valid = editor.validate();

        assertThat(valid).isFalse();
        assertThat(rowsOf(editor)).allSatisfy(
                row -> assertThat(((ComboBox<?>) firstSelectBoxOf(row)).isInvalid()).isTrue());
    }

    @Test
    void validate_withoutConditions_isTrue() {
        assertThat(new ConditionListEditor(adventureData).validate()).isTrue();
    }

    private static UI attachedUi() {
        UI ui = new UI();
        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        ui.getInternals().setSession(session);
        UI.setCurrent(ui);
        return ui;
    }

    @SuppressWarnings("unchecked")
    private static void chooseAndAdd(ConditionListEditor editor, String conditionLabel) {
        ConditionSelector selector = editor.getChildren().filter(ConditionSelector.class::isInstance)
                .map(ConditionSelector.class::cast).findFirst().orElseThrow();
        ComboBox<Object> typeSelector = (ComboBox<Object>) selector.getChildren()
                .filter(ComboBox.class::isInstance).findFirst().orElseThrow();
        Button add = (Button) selector.getChildren().filter(Button.class::isInstance).findFirst().orElseThrow();
        Object type = typeSelector.getListDataView().getItems()
                .filter(item -> conditionLabel.equals(typeSelector.getItemLabelGenerator().apply(item)))
                .findFirst().orElseThrow();
        typeSelector.setValue(type);
        ComponentUtil.fireEvent(add, new ClickEvent<>(add));
    }

    // ConditionRow (Details) -> Div -> ConditionEditorComponent -> first select box
    private static Component firstSelectBoxOf(ConditionRow row) {
        ConditionEditorComponent<?> editor = row.getChildren()
                .filter(c -> c instanceof Div).findFirst()
                .flatMap(div -> ((Div) div).getChildren()
                        .filter(c -> c instanceof ConditionEditorComponent).findFirst())
                .map(c -> (ConditionEditorComponent<?>) c)
                .orElseThrow();
        return editor.firstSelectBox().orElseThrow();
    }

    // focus() and scrollIntoView() reach the browser as pending JavaScript invocations; reading them clears the queue.
    private static List<String> pendingCallsFor(UI ui, Component component) {
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        return ui.getInternals().dumpPendingJavaScriptInvocations().stream()
                .map(pending -> pending.getInvocation())
                .filter(invocation -> invocation.getParameters().contains(component.getElement()))
                .map(invocation -> invocation.getExpression())
                .toList();
    }
}
