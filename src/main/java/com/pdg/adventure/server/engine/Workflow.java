package com.pdg.adventure.server.engine;

import org.jspecify.annotations.NonNull;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandLookup;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommandChain;
import com.pdg.adventure.server.parser.GenericCommandDescription;

/**
 * An adventure's global commands, held as three tables:
 * <ul>
 *   <li><b>Workflow II</b> ({@code workflowTwo}) — run automatically after every parsed sub-command,
 *       regardless of what the player typed ({@link #runWorkflowTwo()}).</li>
 *   <li><b>Workflow I</b> ({@code workflowOne}) — run automatically whenever the current location's
 *       description is (re)shown: on arrival via movement, and on an explicit look/describe
 *       ({@link #runWorkflowOne()}). Re-fires on every redescribe of the same location by
 *       design (see docs/superpowers/specs/2026-09-11-process-arrival-timing-design.md); an
 *       author who wants "only once" adds their own guard condition. Output order: this method
 *       returns the matched entries' joined message rather than telling it itself — the caller
 *       (e.g. {@code MovePlayerAction}) appends it after its own message (the destination's
 *       arrival description), so the description prints first and the Workflow I text follows
 *       it, same ordering as Workflow II.</li>
 *   <li><b>{@code responses}</b> — a fallback table, consulted by {@link #respondTo} only
 *       when no location/pocket command matched the typed verb. Keyed by exact
 *       {@link CommandDescription}.</li>
 * </ul>
 * The domain terms are <i>Workflow I</i>, <i>Workflow II</i> and <i>Responses</i> (see the
 * authoring UI). Each table key maps to a {@link CommandChain} rather than a single {@link
 * Command} - mirroring {@code GenericCommandProvider}'s location/item command tables - so an
 * author can add multiple rows sharing the same verb+adjective+noun (e.g. two "switch lamp"
 * Responses, one gated on a PREPOSITION-"on" condition and one on "off") and have every one of
 * them tried in insertion order until one's preconditions pass, instead of the second row
 * silently overwriting the first.
 */
public class Workflow {

    private static final Comparator<CommandDescription> ALPHABETICAL = Comparator
            .comparing(CommandDescription::getVerb, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(CommandDescription::getAdjective, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(CommandDescription::getNoun, String.CASE_INSENSITIVE_ORDER);

    private final Map<CommandDescription, CommandChain> workflowTwo;
    private final Map<CommandDescription, CommandChain> responses;
    private final Map<CommandDescription, CommandChain> workflowOne;
    private boolean runningWorkflowOne;

    public Workflow() {
        workflowTwo = new TreeMap<>();
        responses = new TreeMap<>();
        workflowOne = new TreeMap<>();
    }

    public void addWorkflowTwoEntry(GenericCommandDescription aCommandDescription, Command aCommand) {
        chainFor(workflowTwo, aCommandDescription).addCommand(aCommand);
    }

    public void addResponse(GenericCommandDescription aCommandDescription, Command aCommand) {
        chainFor(responses, aCommandDescription).addCommand(aCommand);
    }

    public void addWorkflowOneEntry(GenericCommandDescription aCommandDescription, Command aCommand) {
        chainFor(workflowOne, aCommandDescription).addCommand(aCommand);
    }

    public void removeWorkflowTwoEntry(GenericCommandDescription aCommandDescription, Command aCommand) {
        removeFrom(workflowTwo, aCommandDescription, aCommand);
    }

    public void removeResponse(GenericCommandDescription aCommandDescription, Command aCommand) {
        removeFrom(responses, aCommandDescription, aCommand);
    }

    public void removeWorkflowOneEntry(GenericCommandDescription aCommandDescription, Command aCommand) {
        removeFrom(workflowOne, aCommandDescription, aCommand);
    }

    private static CommandChain chainFor(Map<CommandDescription, CommandChain> aTable,
            GenericCommandDescription aCommandDescription) {
        return aTable.computeIfAbsent(aCommandDescription, _ -> new GenericCommandChain());
    }

    private static void removeFrom(Map<CommandDescription, CommandChain> aTable,
            GenericCommandDescription aCommandDescription, Command aCommand) {
        CommandChain chain = aTable.get(aCommandDescription);
        if (chain != null) {
            chain.removeCommand(aCommand);
        }
    }

    public ExecutionResult runWorkflowTwo() {
        return getExecutionResult(workflowTwo);
    }

    /**
     * Not re-entrant: a Workflow I entry that itself describes the location (a Look action) would otherwise fire
     * Workflow I again, without end. A nested call returns an empty result instead.
     */
    public ExecutionResult runWorkflowOne() {
        if (runningWorkflowOne) {
            return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        }
        runningWorkflowOne = true;
        try {
            return getExecutionResult(workflowOne);
        } finally {
            runningWorkflowOne = false;
        }
    }

    @NonNull
    private ExecutionResult getExecutionResult(final Map<CommandDescription, CommandChain> someEntries) {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS);
        List<Map.Entry<CommandDescription, CommandChain>> sortedEntries = someEntries.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(ALPHABETICAL))
                .toList();
        for (Map.Entry<CommandDescription, CommandChain> commandEntry : sortedEntries) {
            ExecutionResult innerResult = commandEntry.getValue().execute();
            String innerMessage = innerResult.getResultMessage();
            if (!innerMessage.isEmpty()) {
                result.setResultMessage((result.getResultMessage() +
                                         " " +
                                         innerMessage).trim());
            }
            if (innerResult.isExit()) {
                break;      // EXIT ends the table; the flag is not passed to the table's result, so the caller carries on
            }
        }
        return result;
    }

    public ExecutionResult respondTo(CommandDescription aCommand) {
        ExecutionResult result = new CommandExecutionResult();
        CommandChain chain = CommandLookup.find(responses, aCommand);
        if (chain != null) {
            result = chain.execute();
        }
        return result;
    }

}
