package com.pdg.adventure.view.command.action;

import java.util.List;

import static com.pdg.adventure.view.command.NameResolver.num;
import static com.pdg.adventure.view.command.NameResolver.txt;

import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariablesActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.action.TurnsActionData;

/** Actions on variables: setting, changing and printing them. Editor entries for {@link ActionEditorRegistry}. */
final class VariableActionEditors {

    private VariableActionEditors() {
    }

    static List<ActionEditorEntry<?>> entries() {
        return List.of(
                new ActionEditorEntry<>(SetVariableActionData.class, 40, "Set Variable",
                        "Set a named variable to a specific value",
                        "Set Variable Action", () -> new SetVariableActionData(null, null), SetVariableActionEditor::new,
                        (d, n) -> "SETVAR " + txt(d.getVariableName()) + " = " + num(d.getValue())),
                new ActionEditorEntry<>(IncrementVariableActionData.class, 20, "Increment Variable",
                        "Increment a named variable by an amount",
                        "Increment Variable Action", IncrementVariableActionData::new, IncrementVariableActionEditor::new,
                        (d, n) -> "INCVAR " + txt(d.getVariableName()) + " += " + num(d.getValue())),
                new ActionEditorEntry<>(DecrementVariableActionData.class, 11, "Decrement Variable",
                        "Decrement a named variable by an amount",
                        "Decrement Variable Action", DecrementVariableActionData::new, (d, adventure) -> new DecrementVariableActionEditor(d),
                        (d, n) -> "DECVAR " + txt(d.getVariableName()) + " -= " + num(d.getValue())),
                new ActionEditorEntry<>(AddVariableActionData.class, 1, "Add Variable",
                        "Add the value of one variable to another",
                        "Add Variable Action", AddVariableActionData::new, AddVariableActionEditor::new,
                        (d, n) -> "ADD " + txt(d.getFirstVariableName()) + " TO " + txt(d.getSecondVariableName())),
                new ActionEditorEntry<>(SubtractVariableActionData.class, 42, "Subtract Variable",
                        "Subtract the value of one variable from another",
                        "Subtract Variable Action", SubtractVariableActionData::new, SubtractVariableActionEditor::new,
                        (d, n) -> "DEDUCT " + txt(d.getFirstVariableName()) + " FROM " + txt(d.getSecondVariableName())),
                new ActionEditorEntry<>(RandomActionData.class, 37, "Random",
                        "Set a variable to a random number from 0 to 99; a new name creates the variable",
                        "Random Action", RandomActionData::new, RandomActionEditor::new,
                        (d, n) -> "RANDOM -> " + txt(d.getVariableName())),
                new ActionEditorEntry<>(PrintActionData.class, 35, "Print",
                        "Print the value of a variable, e.g. 14, without ending the line; the next text continues on it",
                        "Print Action", PrintActionData::new, PrintActionEditor::new,
                        (d, n) -> "PRINT " + txt(d.getVariableName())),
                new ActionEditorEntry<>(DiagnoseVariableActionData.class, 14, "Diagnose Variable",
                        "Print a variable's name and value, e.g. VISITED : 14",
                        "Diagnose Variable Action", DiagnoseVariableActionData::new, DiagnoseVariableActionEditor::new,
                        (d, n) -> "DIAGNOSE_VAR " + txt(d.getVariableName())),
                new ActionEditorEntry<>(DiagnoseVariablesActionData.class, 15, "Diagnose Variables",
                        "Print all variables and their values, one per line",
                        "Diagnose Variables Action", DiagnoseVariablesActionData::new, (d, adventure) -> new DiagnoseVariablesActionEditor(d),
                        (_, _) -> "DIAGNOSE_VARS"),
                new ActionEditorEntry<>(TurnsActionData.class, 46, "Turns",
                        "Tell the player how many turns they have taken (the TURNS variable)",
                        "Turns Action", TurnsActionData::new, (d, adventure) -> new TurnsActionEditor(d),
                        (_, _) -> "TURNS"));
    }
}
