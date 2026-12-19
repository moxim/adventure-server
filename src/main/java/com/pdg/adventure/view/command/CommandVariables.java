package com.pdg.adventure.view.command;

import java.util.LinkedHashMap;
import java.util.Map;

import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VariableData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.reference.DefinesVariable;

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
            if (action instanceof DefinesVariable defines) {
                add(result, defines.getVariableName(), defines.startValue());
            }
        }
        return result;
    }

    /**
     * Makes the adventure's variables the stored ones plus the new variables the command creates; every other name
     * the editors added while the author worked (typos, names they replaced) and any start value they changed is
     * dropped again.
     *
     * @return the variables as they are now stored
     */
    static Map<String, Integer> keepStoredAndDefined(VariableData someVariables, Map<String, Integer> aStored,
                                                     CommandData aCommand) {
        Map<String, Integer> wanted = new LinkedHashMap<>(aStored);
        definedBy(aCommand).forEach(wanted::putIfAbsent);
        someVariables.getVariables().clear();
        someVariables.getVariables().putAll(wanted);
        return wanted;
    }

    private static void add(Map<String, Integer> someVariables, String aName, int aStartValue) {
        if (aName != null && !aName.isBlank()) {
            someVariables.putIfAbsent(aName.trim(), aStartValue);
        }
    }
}
