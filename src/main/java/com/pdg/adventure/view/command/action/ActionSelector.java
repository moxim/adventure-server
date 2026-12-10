package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.Setter;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.pdg.adventure.model.action.*;

/**
 * Component for selecting an action type and creating its corresponding editor.
 * Displays a dropdown list of available action types and a "Use" button to create the editor.
 */
public class ActionSelector extends HorizontalLayout {
    private final ComboBox<ActionTypeDescriptor> typeSelector;
    @Setter
    private transient ActionEditorSelectedListener editorSelectedListener;

    public ActionSelector() {

        // Create the dropdown with all available action types
        typeSelector = new ComboBox<>("Select Action Type");
        typeSelector.setItems(getAvailableActionTypes());
        typeSelector.setItemLabelGenerator(ActionTypeDescriptor::displayName);
        typeSelector.setPlaceholder("Choose an action...");
        typeSelector.setWidthFull();
        typeSelector.getStyle().set("--vaadin-combo-box-overlay-width", "28em");

         Button addButton = new Button("Add");
        addButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addButton.setEnabled(false);

        // Enable the button only when an action is selected
        typeSelector.addValueChangeListener(e -> addButton.setEnabled(e.getValue() != null));

        // Handle the Use button click
        addButton.addClickListener(_ -> {
            ActionTypeDescriptor selected = typeSelector.getValue();
            if (selected != null && editorSelectedListener != null) {
                    editorSelectedListener.onEditorSelected(selected.createData());
                    typeSelector.clear();
                    addButton.setEnabled(false);
            }
        });

        // Layout setup
        setWidthFull();
        setAlignItems(Alignment.END);
        add(typeSelector, addButton);
        expand(typeSelector);
    }

    private List<ActionTypeDescriptor> getAvailableActionTypes() {
        return Stream.of(
        new ActionTypeDescriptor("Move Player", "Move the player to a different location", MovePlayerActionData::new),
        new ActionTypeDescriptor("Move Item", "Move an item to a different container", MoveItemActionData::new),
        new ActionTypeDescriptor("Message", "Display a message to the player", MessageActionData::new),
        new ActionTypeDescriptor("Msg", "Display a message without ending the line; the next text continues on it", MesActionData::new),
        new ActionTypeDescriptor("SystemMsg", "Display one of the system messages, e.g. \"OK.\", without ending the line", SysMesActionData::new),
        new ActionTypeDescriptor("NewLine", "End the line, so the next text starts on a new line", NewLineActionData::new),
        new ActionTypeDescriptor("PictureMode", "Decide when a location's picture is shown on arrival: ON, OFF or DEFAULT", PictureModeActionData::new),
        new ActionTypeDescriptor("ListAt", "Print the items in a location or in your pocket", ListAtActionData::new),
        new ActionTypeDescriptor("Destroy", "Remove an item from the game permanently", DestroyActionData::new),
        new ActionTypeDescriptor("Remove (Un-wear)", "Remove a wearable item from the player", RemoveActionData::new),
        new ActionTypeDescriptor("Increment Variable", "Increment a named variable by an amount", IncrementVariableActionData::new),
        new ActionTypeDescriptor("Decrement Variable", "Decrement a named variable by an amount", DecrementVariableActionData::new),
        new ActionTypeDescriptor("Add Variable", "Add the value of one variable to another", AddVariableActionData::new),
        new ActionTypeDescriptor("Subtract Variable", "Subtract the value of one variable from another", SubtractVariableActionData::new),
        new ActionTypeDescriptor("Describe", "Show the description of an item or location", DescribeActionData::new),
        new ActionTypeDescriptor("Create Item", "Place an item into a container or location", CreateActionData::new),
        new ActionTypeDescriptor("Look", "Describe the player's current location, with its picture", LookActionData::new),
        new ActionTypeDescriptor("Examine", "Describe the item named by the typed noun", ExamineActionData::new),
        new ActionTypeDescriptor("Inventory", "Show the player's inventory", InventoryActionData::new),
        new ActionTypeDescriptor("Take", "Player picks up an item", TakeActionData::new),
        new ActionTypeDescriptor("Drop", "Player drops an item", DropActionData::new),
        new ActionTypeDescriptor("Speak", "Gives the quoted words to the named character as orders", SpeakActionData::new),
        new ActionTypeDescriptor("AutoTake", "Player picks up the item named by the typed noun", AutoTakeActionData::new),
        new ActionTypeDescriptor("AutoDrop", "Player drops the item named by the typed noun", AutoDropActionData::new),
        new ActionTypeDescriptor("AutoWear", "Player wears the item named by the typed noun", AutoWearActionData::new),
        new ActionTypeDescriptor("AutoRemove", "Player removes the worn item named by the typed noun", AutoRemoveActionData::new),
        new ActionTypeDescriptor("Wear", "Player wears a wearable item", WearActionData::new),
        new ActionTypeDescriptor("Ability", "Set what the player can carry: the most weight and the most objects", AbilityActionData::new),
        new ActionTypeDescriptor("Light", "Set an item's light level (lumen)", LightActionData::new),
        new ActionTypeDescriptor("Set Variable", "Set a named variable to a specific value", () -> new SetVariableActionData(null, null)),
        new ActionTypeDescriptor("Quit", "Terminate the game", QuitActionData::new),
        new ActionTypeDescriptor("Save Game", "Save the running game into one of the player's 10 slots", SaveGameActionData::new),
        new ActionTypeDescriptor("Load Game", "List the player's saved games, or restore the one in the typed slot", LoadGameActionData::new),
        new ActionTypeDescriptor("Break", "Stop processing this command chain; other chains are unaffected", BreakActionData::new),
        new ActionTypeDescriptor("Exit", "Leave this table; no further entries run", ExitActionData::new),
        new ActionTypeDescriptor("Call", "Run a sub-workflow, then carry on", CallActionData::new),
        new ActionTypeDescriptor("Picture", "Show a picture to the player", PictureActionData::new),
        new ActionTypeDescriptor("Overlay", "Lay a picture over an area of the picture on show", OverlayActionData::new),
        new ActionTypeDescriptor("Play", "Play a sound, or stop it with 0", PlayActionData::new),
        new ActionTypeDescriptor("Time", "Run Workflow II again when the player does nothing for some seconds; 0 switches it off", TimeActionData::new),
        new ActionTypeDescriptor("Turns", "Tell the player how many turns they have taken (the TURNS variable)", TurnsActionData::new),
        new ActionTypeDescriptor("Random", "Set a variable to a random number from 0 to 99; a new name creates the variable", RandomActionData::new),
        new ActionTypeDescriptor("Print", "Print the value of a variable, e.g. 14, without ending the line; the next text continues on it", PrintActionData::new),
        new ActionTypeDescriptor("Diagnose Variable", "Print a variable's name and value, e.g. VISITED : 14", DiagnoseVariableActionData::new),
        new ActionTypeDescriptor("Diagnose Variables", "Print all variables and their values, one per line", DiagnoseVariablesActionData::new)
        ).sorted(Comparator.comparing(ActionTypeDescriptor::displayName, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @FunctionalInterface
    public interface ActionEditorSelectedListener {
        void onEditorSelected(ActionData data);
    }

    private record ActionTypeDescriptor(String displayName, String description, Supplier<ActionData> factory) {
        public ActionData createData() {
            return factory.get();
        }
    }
}
