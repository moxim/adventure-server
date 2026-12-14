package com.pdg.adventure.view.variable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.reference.Reference;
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
        for (ActionScanner.ScannedReference scanned : ActionScanner.scanReferences(adventureData)) {
            if (scanned.reference().kind() == Reference.Kind.VARIABLE) {
                ActionScanner.Origin origin = scanned.origin();
                usages.computeIfAbsent(scanned.reference().key(), _ -> new ArrayList<>())
                      .add(new VariableUsage(scanned.usageLabel(), origin.locationId(), origin.locationDescription(),
                                             scanned.context(), scanned.commandSpecification(), origin.source()));
            }
        }
        return usages;
    }
}
