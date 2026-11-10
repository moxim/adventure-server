package com.pdg.adventure.view.command;

import java.util.LinkedHashMap;
import java.util.Map;

import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;

/** The variables a command creates by name: the ones its Set Variable and Random actions write to. */
final class CommandVariables {

    private CommandVariables() {
    }

    /**
     * The variables the command's Set Variable and Random actions name, each with the value a new variable starts
     * with: the action's value for Set Variable (0 if it has none), 0 for Random. When an action name repeats,
     * the first one counts. Blank names are ignored.
     */
    static Map<String, Integer> definedBy(CommandData aCommand) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (ActionData action : aCommand.getActions()) {
            if (action instanceof SetVariableActionData setVariable) {
                add(result, setVariable.getVariableName(),
                    setVariable.getVariableValue() == null ? 0 : setVariable.getVariableValue());
            } else if (action instanceof RandomActionData random) {
                add(result, random.getName(), 0);
            }
        }
        return result;
    }

    private static void add(Map<String, Integer> someVariables, String aName, int aStartValue) {
        if (aName != null && !aName.isBlank()) {
            someVariables.putIfAbsent(aName.trim(), aStartValue);
        }
    }
}
