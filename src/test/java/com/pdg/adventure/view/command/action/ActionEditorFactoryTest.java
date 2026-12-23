package com.pdg.adventure.view.command.action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.model.action.ClickModeActionData;
import com.pdg.adventure.model.action.InkActionData;
import com.pdg.adventure.model.action.PaperActionData;
import com.pdg.adventure.model.action.PictureModeActionData;
import com.pdg.adventure.model.action.NewLineActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SysMesActionData;
import com.pdg.adventure.model.action.MesActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.PlayActionData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariablesActionData;
import com.pdg.adventure.model.action.TurnsActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.RemoveActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.ExamineActionData;
import com.pdg.adventure.model.action.LookActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.WearActionData;
import com.pdg.adventure.view.command.action.*;

class ActionEditorFactoryTest {

    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        adventureData.setId("test-adventure");

        // Set up location data
        Map<String, LocationData> locations = new HashMap<>();
        LocationData location = new LocationData();
        location.setId("loc-1");
        locations.put("loc-1", location);
        adventureData.setLocationData(locations);

        // Set up messages
        Map<String, MessageData> messages = new HashMap<>();
        MessageData message = new MessageData("A test message", "Test message");
        messages.put(message.getId(), message);
        adventureData.setMessages(messages);

        // Set up player pocket
        ItemContainerData playerPocket = new ItemContainerData("player-pocket");
        adventureData.setPlayerPocket(playerPocket);
    }

    @Test
    void createEditor_withMovePlayerActionData_shouldReturnMovePlayerActionEditor() {
        // Given
        MovePlayerActionData actionData = new MovePlayerActionData();

        // When
        ActionEditorComponent editor = ActionEditorFactory.createEditor(actionData, adventureData);

        // Then
        assertThat(editor).isNotNull().isInstanceOf(MovePlayerActionEditor.class);
        assertThat(editor.getActionData()).isSameAs(actionData);
    }

    @Test
    void createEditor_withMoveItemActionData_shouldReturnMoveItemActionEditor() {
        // Given
        MoveItemActionData actionData = new MoveItemActionData();

        // When
        ActionEditorComponent editor = ActionEditorFactory.createEditor(actionData, adventureData);

        // Then
        assertThat(editor).isNotNull().isInstanceOf(MoveItemActionEditor.class);
        assertThat(editor.getActionData()).isSameAs(actionData);
    }

    @Test
    void createEditor_withMessageActionData_shouldReturnMessageActionEditor() {
        // Given
        MessageActionData actionData = new MessageActionData();

        // When
        ActionEditorComponent editor = ActionEditorFactory.createEditor(actionData, adventureData);

        // Then
        assertThat(editor).isNotNull().isInstanceOf(MessageActionEditor.class);
        assertThat(editor.getActionData()).isSameAs(actionData);
    }

    @Test
    void createEditor_withDestroyActionData_shouldReturnDestroyActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DestroyActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DestroyActionEditor.class);
    }

    @Test
    void createEditor_withRemoveActionData_shouldReturnRemoveActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new RemoveActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(RemoveActionEditor.class);
    }

    @Test
    void createEditor_withIncrementVariableActionData_shouldReturnIncrementVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new IncrementVariableActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(IncrementVariableActionEditor.class);
    }

    @Test
    void createEditor_withMesActionData_shouldReturnMesActionEditor_shownAsMsg() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new MesActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(MesActionEditor.class);
        assertThat(editor.getActionTypeName().replace("ActionData", "")).isEqualTo("Msg");
    }

    @Test
    void createEditor_withPrintActionData_shouldReturnPrintActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new PrintActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(PrintActionEditor.class);
    }

    @Test
    void createEditor_withRandomActionData_shouldReturnRandomActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new RandomActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(RandomActionEditor.class);
    }

    @Test
    void createEditor_withListAtActionData_shouldReturnListAtActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new ListAtActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(ListAtActionEditor.class);
    }

    @Test
    void createEditor_withClickModeActionData_shouldReturnClickModeActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new ClickModeActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(ClickModeActionEditor.class);
    }

    @Test
    void createEditor_withPictureModeActionData_shouldReturnPictureModeActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new PictureModeActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(PictureModeActionEditor.class);
    }

    @Test
    void createEditor_withOverlayActionData_shouldReturnOverlayActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new OverlayActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(OverlayActionEditor.class);
    }

    @Test
    void createEditor_withNewLineActionData_shouldReturnNewLineActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new NewLineActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(NewLineActionEditor.class);
    }

    @Test
    void createEditor_withSysMesActionData_shouldReturnSysMesActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new SysMesActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(SysMesActionEditor.class);
    }

    @Test
    void createEditor_withAddVariableActionData_shouldReturnAddVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new AddVariableActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(AddVariableActionEditor.class);
    }

    @Test
    void createEditor_withSubtractVariableActionData_shouldReturnSubtractVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new SubtractVariableActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(SubtractVariableActionEditor.class);
    }

    @Test
    void createEditor_withDecrementVariableActionData_shouldReturnDecrementVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DecrementVariableActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DecrementVariableActionEditor.class);
    }


    @Test
    void createEditor_withDescribeActionData_shouldReturnDescribeActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DescribeActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DescribeActionEditor.class);
    }

    @Test
    void createEditor_withAbilityActionData_shouldReturnAbilityActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new AbilityActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(AbilityActionEditor.class);
    }

    @Test
    void createEditor_withPlayActionData_shouldReturnPlayActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new PlayActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(PlayActionEditor.class);
    }

    @Test
    void createEditor_withCreateActionData_shouldReturnCreateActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new CreateActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(CreateActionEditor.class);
    }

    @Test
    void createEditor_withInventoryActionData_shouldReturnInventoryActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new InventoryActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(InventoryActionEditor.class);
    }

    @Test
    void createEditor_withTimeActionData_shouldReturnTimeActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(
                new com.pdg.adventure.model.action.TimeActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(TimeActionEditor.class);
    }

    @Test
    void createEditor_withTurnsActionData_shouldReturnTurnsActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new TurnsActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(TurnsActionEditor.class);
    }

    @Test
    void createEditor_withDiagnoseVariableActionData_shouldReturnDiagnoseVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DiagnoseVariableActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DiagnoseVariableActionEditor.class);
    }

    @Test
    void createEditor_withDiagnoseVariablesActionData_shouldReturnDiagnoseVariablesActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DiagnoseVariablesActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DiagnoseVariablesActionEditor.class);
    }

    @Test
    void createEditor_withTakeActionData_shouldReturnTakeActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new TakeActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(TakeActionEditor.class);
    }

    @Test
    void createEditor_withDropActionData_shouldReturnDropActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new DropActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(DropActionEditor.class);
    }

    @Test
    void createEditor_withWearActionData_shouldReturnWearActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new WearActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(WearActionEditor.class);
    }

    @Test
    void createEditor_withLightActionData_shouldReturnLightActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new LightActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(LightActionEditor.class);
    }

    @Test
    void createEditor_withSetVariableActionData_shouldReturnSetVariableActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new SetVariableActionData(null, null), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(SetVariableActionEditor.class);
    }

    @Test
    void createEditor_withQuitActionData_shouldReturnQuitActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new QuitActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(QuitActionEditor.class);
    }

    @Test
    void createEditor_withLookActionData_shouldReturnLookActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new LookActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(LookActionEditor.class);
    }

    @Test
    void createEditor_withExamineActionData_shouldReturnExamineActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new ExamineActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(ExamineActionEditor.class);
    }

    @Test
    void createEditor_withBreakActionData_shouldReturnBreakActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new BreakActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(BreakActionEditor.class);
    }

    @Test
    void createEditor_withExitActionData_shouldReturnExitActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new ExitActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(ExitActionEditor.class);
    }

    @Test
    void createEditor_withCallActionData_shouldReturnCallActionEditor() {
        ActionEditorComponent editor = ActionEditorFactory.createEditor(new CallActionData(), adventureData);
        assertThat(editor).isNotNull().isInstanceOf(CallActionEditor.class);
    }

    @Test
    void createEditor_withUnsupportedActionType_shouldThrowUnsupportedOperationException() {
        // Given
        ActionData unsupportedAction = new UnsupportedActionData();

        // When & Then
        assertThatThrownBy(() -> ActionEditorFactory.createEditor(unsupportedAction, adventureData))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("No editor available for action type")
                .hasMessageContaining("UnsupportedActionData");
    }

    @Test
    void createEditor_shouldInitializeEditorUI() {
        // Given
        MovePlayerActionData actionData = new MovePlayerActionData();

        // When
        ActionEditorComponent editor = ActionEditorFactory.createEditor(actionData, adventureData);

        // Then - Editor should be initialized (UI built)
        assertThat(editor).isNotNull();
        // The editor should have child components after initialization
        assertThat(editor.getChildren().count()).isGreaterThan(0);
    }

    /**
     * Test helper class representing an unsupported action type
     */
    private static class UnsupportedActionData extends ActionData {
        @Override
        public String getActionName() {
            return "Unsupported Action";
        }
    }

    @Test
    void createEditor_withAutoTake2ActionData_shouldReturnAutoTake2ActionEditor() {
        assertThat(ActionEditorFactory.createEditor(new AutoTake2ActionData(), adventureData))
                .isInstanceOf(AutoTake2ActionEditor.class);
    }

    @Test
    void createEditor_withInkOrPaperActionData_shouldReturnTheirEditors() {
        assertThat(ActionEditorFactory.createEditor(new InkActionData(), adventureData))
                .isInstanceOf(InkActionEditor.class);
        assertThat(ActionEditorFactory.createEditor(new PaperActionData(), adventureData))
                .isInstanceOf(PaperActionEditor.class);
    }
}
