package com.pdg.adventure.view.variable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.view.support.ActionScanner;
import com.pdg.adventure.view.support.TrackedUsage;

/**
 * Finds where an adventure names its variables: the actions that set, change, print or diagnose a variable and the
 * conditions that compare one, in every place a command can live (see {@link ActionScanner}). A variable is only
 * stored in the adventure when the editor saved it, so the commands are the authority on which variables are in use.
 */
public final class VariableUsageTracker {

    private VariableUsageTracker() {
    }

    /**
     * One place that names a variable.
     *
     * @param usageType            what names it, e.g. {@code Set Variable Action} or {@code Equals Condition}
     * @param locationId           the location the command belongs to or lies in; {@code null} when it has none
     * @param locationDescription  that location's short description; may be {@code null}
     * @param context              the number of the action or condition in its command
     * @param commandSpecification the trigger of the command
     * @param source               what holds the command when that is not a location's own command list, e.g.
     *                             {@code Item 'brass key'} or {@code Workflow I entry}; {@code null} otherwise
     */
    public record VariableUsage(String usageType, String locationId, String locationDescription, String context,
                                String commandSpecification, String source) implements TrackedUsage {

        @Override
        public String getDisplayText() {
            String locationName = locationDescription != null ? locationDescription : locationId;
            StringBuilder text = new StringBuilder(usageType).append(": ");
            if (source == null) {
                text.append("In '").append(locationName).append('\'');
            } else {
                text.append(source);
                if (locationName != null) {
                    text.append(" in '").append(locationName).append('\'');
                }
            }
            return text.append(" | Command: ").append(commandSpecification).append(" | ").append(context).toString();
        }
    }

    /** What names which variables: the type of the action or condition and the names it holds. */
    private record Naming(String usageType, List<String> names) {
    }

    /**
     * Where the adventure names the variable.
     *
     * @return the usages, empty when the adventure or the name is {@code null}
     */
    public static List<VariableUsage> findVariableUsages(AdventureData adventureData, String variableName) {
        if (adventureData == null || variableName == null) {
            return new ArrayList<>();
        }
        return findAllUsages(adventureData).getOrDefault(variableName, new ArrayList<>());
    }

    /**
     * Every variable that a command names, with the places that name it. One pass over the adventure, for views
     * that show all variables at once.
     *
     * @return the usages by variable name, empty when the adventure is {@code null}
     */
    public static Map<String, List<VariableUsage>> findAllUsages(AdventureData adventureData) {
        Map<String, List<VariableUsage>> usages = new LinkedHashMap<>();
        for (ActionScanner.ScannedAction scanned : ActionScanner.scan(adventureData, ActionData.class)) {
            Naming naming = namingOf(scanned.action());
            if (naming != null) {
                record(naming, "Action #" + scanned.actionNumber(), scanned.commandSpecification(),
                       scanned.origin(), usages);
            }
        }
        for (ActionScanner.ScannedCondition scanned : ActionScanner.scanConditions(adventureData,
                                                                                    PreConditionData.class)) {
            Naming naming = namingOf(scanned.condition());
            if (naming != null) {
                record(naming, "Condition #" + scanned.conditionNumber(), scanned.commandSpecification(),
                       scanned.origin(), usages);
            }
        }
        return usages;
    }

    private static void record(Naming naming, String context, String commandSpecification,
                               ActionScanner.Origin origin, Map<String, List<VariableUsage>> usages) {
        for (String name : naming.names()) {
            if (name != null && !name.isBlank()) {
                usages.computeIfAbsent(name, _ -> new ArrayList<>())
                      .add(new VariableUsage(naming.usageType(), origin.locationId(), origin.locationDescription(),
                                             context, commandSpecification, origin.source()));
            }
        }
    }

    private static Naming namingOf(ActionData action) {
        return switch (action) {
            case SetVariableActionData set -> new Naming("Set Variable Action", names(set.getVariableName()));
            case IncrementVariableActionData increment ->
                    new Naming("Increment Variable Action", names(increment.getVariableName()));
            case DecrementVariableActionData decrement ->
                    new Naming("Decrement Variable Action", names(decrement.getVariableName()));
            case AddVariableActionData add ->
                    new Naming("Add Variable Action", names(add.getFirstVariableName(), add.getSecondVariableName()));
            case SubtractVariableActionData subtract ->
                    new Naming("Subtract Variable Action", names(subtract.getFirstVariableName(), subtract.getSecondVariableName()));
            case RandomActionData random -> new Naming("Random Action", names(random.getVariableName()));
            case PrintActionData print -> new Naming("Print Action", names(print.getVariableName()));
            case DiagnoseVariableActionData diagnose ->
                    new Naming("Diagnose Variable Action", names(diagnose.getVariableName()));
            default -> null;
        };
    }

    private static Naming namingOf(PreConditionData condition) {
        return switch (condition) {
            case EqualsConditionData equals -> new Naming("Equals Condition", names(equals.getVariableName()));
            case GreaterThanConditionData greater ->
                    new Naming("Greater Than Condition", names(greater.getVariableName()));
            case LessThanConditionData less -> new Naming("Less Than Condition", names(less.getVariableName()));
            case SameConditionData same ->
                    new Naming("Same Condition", names(same.getFirstVariableName(), same.getSecondVariableName()));
            default -> null;
        };
    }

    private static List<String> names(String... someNames) {
        return Arrays.asList(someNames);
    }
}
