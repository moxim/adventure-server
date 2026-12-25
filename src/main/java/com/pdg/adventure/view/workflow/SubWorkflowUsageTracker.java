package com.pdg.adventure.view.workflow;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.reference.Reference;
import com.pdg.adventure.view.command.PreconditionActionFormatter;
import com.pdg.adventure.view.support.ActionScanner;
import com.pdg.adventure.view.support.TrackedUsage;
import com.pdg.adventure.view.support.DescriptionTexts;

/**
 * Finds who calls a sub-workflow: every CALL action wherever a command can hold actions (see {@link ActionScanner}).
 * The table's own entries are no callers - they go when the table goes.
 */
public final class SubWorkflowUsageTracker {

    private SubWorkflowUsageTracker() {
    }

    /**
     * One CALL action that runs a sub-workflow.
     *
     * @param source               what holds the command when that is not a location's own command list, e.g.
     *                             {@code Workflow II entry}; {@code null} for a location's own command
     * @param locationDescription  the short description of the location the command belongs to, or its id when it has
     *                             none; {@code null} when the command belongs to no location
     * @param commandSpecification the trigger of the command; for a command without words, what it does
     */
    public record SubWorkflowUsage(String source, String locationDescription, String commandSpecification)
            implements TrackedUsage {

        @Override
        public String getDisplayText() {
            String caller;
            if (source == null) {
                caller = "Location '" + locationDescription + "'";
            } else {
                caller = source + (locationDescription == null ? "" : " in '" + locationDescription + "'");
            }
            return caller + " | Command: " + commandSpecification;
        }
    }

    /**
     * Where the sub-workflow is called from.
     *
     * @return the callers, empty when the adventure or the id is {@code null}
     */
    public static List<SubWorkflowUsage> findCallers(AdventureData adventureData, String aSubWorkflowId) {
        List<SubWorkflowUsage> usages = new ArrayList<>();
        if (adventureData == null || aSubWorkflowId == null) {
            return usages;
        }
        PreconditionActionFormatter formatter = new PreconditionActionFormatter(adventureData);
        Reference callOf = new Reference(Reference.Kind.SUB_WORKFLOW, aSubWorkflowId);
        for (ActionScanner.ScannedCommand scanned : ActionScanner.scanCommands(adventureData)) {
            if (!aSubWorkflowId.equals(scanned.origin().subWorkflowId())) {
                // a command that calls the table twice counts twice
                long calls = countCalls(scanned.command().getActions(), callOf);
                for (long i = 0; i < calls; i++) {
                    usages.add(usageOf(scanned, formatter));
                }
            }
        }
        return usages;
    }

    private static long countCalls(List<ActionData> someActions, Reference aCallOf) {
        if (someActions == null) {
            return 0;
        }
        return someActions.stream().filter(action -> action != null && action.references().contains(aCallOf)).count();
    }

    private static SubWorkflowUsage usageOf(ActionScanner.ScannedCommand aScanned,
                                            PreconditionActionFormatter aFormatter) {
        ActionScanner.Origin origin = aScanned.origin();
        // TODO: Review needed — a location without a short description is named by its id, as elsewhere
        String location = origin.locationDescription() != null ? origin.locationDescription() : origin.locationId();
        return new SubWorkflowUsage(origin.source(), location, triggerOf(aScanned, aFormatter));
    }

    /** The trigger of the command; a command without words is named by what it does. */
    private static String triggerOf(ActionScanner.ScannedCommand aScanned, PreconditionActionFormatter aFormatter) {
        CommandData command = aScanned.command();
        return DescriptionTexts.formatDescription(command.getCommandDescription()).isEmpty()
               ? aFormatter.formatEntryWithoutWords(command.getActions())
               : aScanned.commandSpecification();
    }
}
