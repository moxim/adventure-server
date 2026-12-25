package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.action.PaperActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.view.command.VariableNameSelector;

class ActionListEditorTest {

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
    void editingLeafField_updatesRowSummaryLive() {
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(new SetVariableActionData(null, null)));
        ActionRow row = rowsOf(editor).getFirst();
        assertThat(row.getSummaryText()).isEqualTo("SetVariable: (none)");

        // Simulate the user typing into the editor's fields — no manual refresh.
        List<VariableNameSelector> textFields = textFieldsOf(row);
        textFields.getFirst().setValue("score");

        List<IntegerField> integerFields = integerFieldsOf(row);
        integerFields.getFirst().setValue(10);

        assertThat(row.getSummaryText()).isEqualTo("SetVariable: score = 10");
    }

    @Test
    void editingAnAction_leavesTheGivenActionAsItWas_soLoadingItAgainRestoresTheChoice() {
        SetVariableActionData stored = new SetVariableActionData("score", 1);
        stored.setId("stored-id");
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(stored));

        textFieldsOf(rowsOf(editor).getFirst()).getFirst().setValue("lives");
        integerFieldsOf(rowsOf(editor).getFirst()).getFirst().setValue(7);

        assertThat(stored.getVariableName()).isEqualTo("score");
        assertThat(stored.getValue()).isEqualTo(1);
        editor.setActions(List.of(stored));
        assertThat(textFieldsOf(rowsOf(editor).getFirst()).getFirst().getValue()).isEqualTo("score");
        assertThat(rowsOf(editor).getFirst().getSummaryText()).isEqualTo("SetVariable: score = 1");
    }

    @Test
    void theEditedActions_keepTheirIdsAndCarryTheEdits() {
        SetVariableActionData stored = new SetVariableActionData("score", 1);
        stored.setId("stored-id");
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(stored));

        integerFieldsOf(rowsOf(editor).getFirst()).getFirst().setValue(7);

        SetVariableActionData edited = (SetVariableActionData) editor.getActions().getFirst();
        assertThat(edited).isNotSameAs(stored);
        assertThat(edited.getId()).isEqualTo("stored-id");
        assertThat(edited.getVariableName()).isEqualTo("score");
        assertThat(edited.getValue()).isEqualTo(7);
    }

    @Test
    void addingAnActionFromTheSelector_focusesItsFirstSelectBoxAndScrollsItIntoView() {
        UI ui = attachedUi();
        ActionListEditor editor = new ActionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Add Variable");

        ActionRow row = rowsOf(editor).getFirst();
        VariableNameSelector first = textFieldsOf(row).getFirst();
        assertThat(pendingCallsFor(ui, first)).anyMatch(call -> call.contains("focus"))
                                              .anyMatch(call -> call.contains("scrollIntoView"));
    }

    @Test
    void loadingExistingActions_doesNotMoveTheFocus() {
        UI ui = attachedUi();
        ActionListEditor editor = new ActionListEditor(adventureData);
        ui.add(editor);

        editor.setActions(List.of(new SetVariableActionData(null, null)));

        VariableNameSelector first = textFieldsOf(rowsOf(editor).getFirst()).getFirst();
        assertThat(pendingCallsFor(ui, first)).noneMatch(call -> call.contains("focus") || call.contains("scrollIntoView"));
    }

    @Test
    void addingAnActionWithoutSelectBox_doesNotFail() {
        UI ui = attachedUi();
        ActionListEditor editor = new ActionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Quit");

        assertThat(rowsOf(editor)).hasSize(1);
    }

    @Test
    void validate_marksTheInvalidFieldsOfEveryAction_notOnlyOfTheFirstInvalidOne() {
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(new SetVariableActionData(null, null), new SetVariableActionData(null, null)));

        boolean valid = editor.validate();

        assertThat(valid).isFalse();
        assertThat(rowsOf(editor)).allSatisfy(row -> assertThat(textFieldsOf(row).getFirst().isInvalid()).isTrue());
    }

    @Test
    void addingAnAction_doesNotMarkItsEmptyFieldsInvalid() {
        UI ui = attachedUi();
        ActionListEditor editor = new ActionListEditor(adventureData);
        ui.add(editor);

        chooseAndAdd(editor, "Set Variable");

        assertThat(textFieldsOf(rowsOf(editor).getFirst()).getFirst().isInvalid()).isFalse();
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
    private static void chooseAndAdd(ActionListEditor editor, String actionLabel) {
        ActionSelector selector = editor.getChildren().filter(ActionSelector.class::isInstance)
                .map(ActionSelector.class::cast).findFirst().orElseThrow();
        ComboBox<Object> typeSelector = (ComboBox<Object>) selector.getChildren()
                .filter(ComboBox.class::isInstance).findFirst().orElseThrow();
        Button add = (Button) selector.getChildren().filter(Button.class::isInstance).findFirst().orElseThrow();
        Object type = typeSelector.getListDataView().getItems()
                .filter(item -> actionLabel.equals(typeSelector.getItemLabelGenerator().apply(item)))
                .findFirst().orElseThrow();
        typeSelector.setValue(type);
        ComponentUtil.fireEvent(add, new ClickEvent<>(add));
    }

    // focus() and scrollIntoView() reach the browser as pending JavaScript invocations; reading them clears the queue.
    private static List<String> pendingCallsFor(UI ui, com.vaadin.flow.component.Component component) {
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        return ui.getInternals().dumpPendingJavaScriptInvocations().stream()
                .map(pending -> pending.getInvocation())
                .filter(invocation -> invocation.getParameters().contains(component.getElement()))
                .map(invocation -> invocation.getExpression())
                .toList();
    }

    @Test
    void upAndDown_areGreyedOutAtTheEnds_alsoAfterAMoveAndARemoval() {
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(new SetVariableActionData(null, null), new SetVariableActionData(null, null), new SetVariableActionData(null, null)));
        assertThat(movesOf(editor)).containsExactly("Down", "Up Down", "Up");

        ActionRow first = rowsOf(editor).getFirst();
        button(first, "Down").click();
        assertThat(rowsOf(editor).get(1)).isSameAs(first);
        assertThat(movesOf(editor)).containsExactly("Down", "Up Down", "Up");

        button(rowsOf(editor).getLast(), "Remove").click();
        assertThat(movesOf(editor)).containsExactly("Down", "Up");

        button(rowsOf(editor).getLast(), "Remove").click();
        assertThat(movesOf(editor)).containsExactly("");
    }

    /** The enabled ones of Up and Down, for each row. */
    private List<String> movesOf(ActionListEditor anEditor) {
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

    private List<ActionRow> rowsOf(ActionListEditor editor) {
        return editor.getChildren()
                .filter(c -> c instanceof VerticalLayout)
                .findFirst()
                .map(rowsLayout -> rowsLayout.getChildren()
                        .filter(c -> c instanceof ActionRow)
                        .map(c -> (ActionRow) c)
                        .toList())
                .orElseThrow();
    }

    // ActionRow (Details) -> Div -> ActionEditorComponent -> variable-name dropdown
    private List<VariableNameSelector> textFieldsOf(ActionRow row) {
        ActionEditorComponent editor = row.getChildren()
                .filter(c -> c instanceof Div).findFirst()
                .flatMap(div -> ((Div) div).getChildren()
                        .filter(c -> c instanceof ActionEditorComponent).findFirst())
                .map(c -> (ActionEditorComponent) c)
                .orElseThrow();
        return editor.getChildren()
                .filter(c -> c instanceof VariableNameSelector)
                .map(c -> (VariableNameSelector) c)
                .toList();
    }

    private List<IntegerField> integerFieldsOf(ActionRow row) {
        ActionEditorComponent editor = row.getChildren()
                .filter(c -> c instanceof Div).findFirst()
                .flatMap(div -> ((Div) div).getChildren()
                        .filter(c -> c instanceof ActionEditorComponent).findFirst())
                .map(c -> (ActionEditorComponent) c)
                .orElseThrow();
        return editor.getChildren()
                .filter(c -> c instanceof IntegerField)
                .map(c -> (IntegerField) c)
                .toList();
    }

    @Test
    void editingAFieldInsideARow_isAChangeToo() {
        PaperActionData paper = new PaperActionData();
        paper.setColour("#0000FF");
        ActionListEditor editor = new ActionListEditor(adventureData);
        editor.setActions(List.of(paper));
        AtomicInteger changes = new AtomicInteger();
        editor.setOnChange(changes::incrementAndGet);
        ActionRow row = rowsOf(editor).getFirst();

        ColourActionEditorContract.field(row).setValue("Red");

        assertThat(changes).hasPositiveValue();
        assertThat(row.getSummaryText()).isEqualTo("Paper: Red");
        assertThat(((PaperActionData) editor.getActions().getFirst()).getColour()).isEqualTo("#FF0000");
    }
}
