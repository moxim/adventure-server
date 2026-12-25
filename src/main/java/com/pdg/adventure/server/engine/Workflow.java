package com.pdg.adventure.server.engine;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.server.parser.CommandLookup;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommandChain;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

/**
 * An adventure's global commands, held as three tables and any number of sub-workflows:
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
 *   <li><b>Sub-workflows</b> - run only when called ({@link #call}), their entries top to bottom in the author's
 *       order. Whoever started the table that calls decides which entries run: Workflow I and II run every entry,
 *       otherwise (the default, and {@link #whileMatchingWords}) the typed words have to match.</li>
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

    /** The most sub-workflow calls that can be running inside one another, as in PAW. */
    public static final int MAX_CALL_DEPTH = 10;

    private static final Logger LOG = LoggerFactory.getLogger(Workflow.class);

    private static final Comparator<CommandDescription> ALPHABETICAL = Comparator
            .comparing(CommandDescription::getVerb, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(CommandDescription::getAdjective, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(CommandDescription::getNoun, String.CASE_INSENSITIVE_ORDER);

    private final Map<CommandDescription, CommandChain> workflowTwo;
    private final Map<CommandDescription, CommandChain> responses;
    private final Map<CommandDescription, CommandChain> workflowOne;
    private final Map<String, List<TableEntry>> subWorkflows = new HashMap<>();
    private boolean runningWorkflowOne;
    /** Whether a sub-workflow called now runs every entry instead of those matching the typed words. */
    private boolean runsEveryEntry;
    private int callDepth;

    private record TableEntry(CommandDescription words, Command command) {
    }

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

    public void addSubWorkflow(String anId) {
        entriesOf(anId);
    }

    public void addSubWorkflowEntry(String anId, GenericCommandDescription aCommandDescription, Command aCommand) {
        entriesOf(anId).add(new TableEntry(aCommandDescription, aCommand));
    }

    private List<TableEntry> entriesOf(String anId) {
        return subWorkflows.computeIfAbsent(anId, _ -> new ArrayList<>());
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
        return runWith(true, () -> getExecutionResult(workflowTwo));
    }

    /** Runs something that matches words, such as a character's order, even in the middle of Workflow I or II. */
    public ExecutionResult whileMatchingWords(Supplier<ExecutionResult> aRun) {
        return runWith(false, aRun);
    }

    /** Whether entries are being picked by the typed words; false while Workflow I or II runs every entry. */
    public boolean isMatchingWords() {
        return !runsEveryEntry;
    }

    private ExecutionResult runWith(boolean isEveryEntry, Supplier<ExecutionResult> aRun) {
        boolean previous = runsEveryEntry;
        runsEveryEntry = isEveryEntry;
        try {
            return aRun.get();
        } finally {
            runsEveryEntry = previous;
        }
    }

    /**
     * Runs a sub-workflow and returns what its entries said. The entries run in the order they were added, until one
     * exits or has a failing action; the call succeeds all the same, so the caller carries on. The result never
     * carries an EXIT. A call nested more than {@link #MAX_CALL_DEPTH} deep does not run and fails with
     * {@link SystemMessageKey#SM83}; a table that does not exist does nothing. If a failing action ended the table, the
     * result says so in {@link ExecutionResult#isActionFailed}, though it is a success.
     *
     * @param aTypedWords what an entry has to match, unless Workflow I or II is the caller
     */
    public ExecutionResult call(String anId, CommandDescription aTypedWords) {
        return call(anId, aTypedWords, false);
    }

    /** @param isForItemInTurn whether Do All filled in the adjective; an entry without one answers then, too */
    public ExecutionResult call(String anId, CommandDescription aTypedWords, boolean isForItemInTurn) {
        if (callDepth >= MAX_CALL_DEPTH) {
            LOG.warn("Sub-workflow {} not run: more than {} calls inside one another", anId, MAX_CALL_DEPTH);
            return new CommandExecutionResult(ExecutionResult.State.FAILURE, SystemMessageKey.SM83.defaultText());
        }
        List<TableEntry> entries = subWorkflows.get(anId);
        if (entries == null) {
            LOG.warn("There is no sub-workflow {}", anId);
            entries = List.of();
        }
        callDepth++;
        try {
            return runEntries(entries, aTypedWords, isForItemInTurn);
        } finally {
            callDepth--;
        }
    }

    private ExecutionResult runEntries(List<TableEntry> someEntries, CommandDescription aTypedWords,
                                       boolean isForItemInTurn) {
        List<String> messages = new ArrayList<>();
        Set<CommandDescription> brokenWords = new HashSet<>();
        for (TableEntry entry : someEntries) {
            if (brokenWords.contains(entry.words()) || !isDue(entry, aTypedWords, isForItemInTurn)) {
                continue;
            }
            ExecutionResult fromEntry = execute(entry.command(), messages);
            addText(messages, fromEntry);
            if (fromEntry.isExit() || fromEntry.isActionFailed()) {
                return tableResult(messages, fromEntry.isActionFailed());
            }
            if (isSuccess(fromEntry) && containsBreak(entry.command())) {
                brokenWords.add(entry.words());
            }
        }
        return tableResult(messages, false);
    }

    private boolean isDue(TableEntry anEntry, CommandDescription aTypedWords, boolean isForItemInTurn) {
        if (runsEveryEntry) {
            return true;
        }
        return isForItemInTurn ? CommandLookup.matchesItemInTurn(anEntry.words(), aTypedWords)
                               : CommandLookup.matches(anEntry.words(), aTypedWords);
    }

    /** Runs the command; if it ends the game, the texts of the entries before it go along. */
    private static ExecutionResult execute(Command aCommand, List<String> someTextsBefore) {
        try {
            return aCommand.execute();
        } catch (QuitException quit) {
            throw quit.after(String.join(System.lineSeparator(), someTextsBefore), System.lineSeparator());
        }
    }

    /** An entry with unmet preconditions is skipped silently, as in Workflow I and II. */
    private static void addText(List<String> someTexts, ExecutionResult aResult) {
        if ((isSuccess(aResult) || aResult.isActionFailed()) && !aResult.getResultMessage().isBlank()) {
            someTexts.add(aResult.getResultMessage());
        }
    }

    private static boolean isSuccess(ExecutionResult aResult) {
        return aResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }

    private static boolean containsBreak(Command aCommand) {
        return aCommand.getActions().stream().anyMatch(Action::isBreak);
    }

    private static ExecutionResult tableResult(List<String> someTexts, boolean isActionFailed) {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS,
                                                            String.join(System.lineSeparator(), someTexts));
        if (isActionFailed) {
            result.setActionFailed();
        }
        return result;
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
            return runWith(true, () -> getExecutionResult(workflowOne));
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
            ExecutionResult innerResult;
            try {
                innerResult = commandEntry.getValue().execute();
            } catch (QuitException quit) {
                throw quit.after(result.getResultMessage(), " ");
            }
            String innerMessage = innerResult.getResultMessage();
            // As in PAW, an entry whose condition fails drops silently to the next one; a failing action still tells why.
            boolean told = innerResult.getExecutionState() == ExecutionResult.State.SUCCESS || innerResult.isActionFailed();
            if (told && !innerMessage.isEmpty()) {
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
        return respondTo(aCommand, false);
    }

    /** @param isForItemInTurn whether Do All filled in the adjective; a Response without one answers then, too */
    public ExecutionResult respondTo(CommandDescription aCommand, boolean isForItemInTurn) {
        ExecutionResult result = new CommandExecutionResult();
        CommandChain chain = isForItemInTurn ? CommandLookup.findForItemInTurn(responses, aCommand)
                                             : CommandLookup.find(responses, aCommand);
        if (chain != null) {
            result = chain.execute();
        }
        return result;
    }

}
