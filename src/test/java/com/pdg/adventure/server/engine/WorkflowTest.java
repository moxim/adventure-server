package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

class WorkflowTest {

    private Workflow workflow;

    @BeforeEach
    void setUp() {
        GameContext gameContext = new GameContext();
        workflow = gameContext.setUpWorkflows();
    }

    @Test
    void runWorkflowTwo_executesWorkflowTwoInAlphabeticalVerbOrder_regardlessOfInsertionOrder() {
        addWorkflowTwoEntry(new GenericCommandDescription("zoo"), "Zoo message.");
        addWorkflowTwoEntry(new GenericCommandDescription("apple"), "Apple message.");
        addWorkflowTwoEntry(new GenericCommandDescription("middle"), "Middle message.");

        String result = workflow.runWorkflowTwo().getResultMessage();

        assertThat(result).contains("Apple message.", "Middle message.", "Zoo message.");
        assertThat(result.indexOf("Apple message.")).isLessThan(result.indexOf("Middle message."));
        assertThat(result.indexOf("Middle message.")).isLessThan(result.indexOf("Zoo message."));
    }

    // a former Workflow set-up registered a sentinel entry keyed ("~", "~", "~")
    // whose action prints the turn prompt ("What now? > "; SM2) - it must keep coming after every
    // author-authored ambient message each turn, the way the old TreeMap iteration (sorted by the
    // "verb|adjective|noun" description string, where '|' and '~' both sort above lowercase
    // letters) already guaranteed. String.CASE_INSENSITIVE_ORDER must preserve that.
    @Test
    void runWorkflowTwo_stillOrdersTheTurnPromptSentinelLast() {
        addWorkflowTwoEntry(new GenericCommandDescription("zebra"), "Zebra message.");
        addWorkflowTwoEntry(new GenericCommandDescription("apple"), "Apple message.");
        addWorkflowTwoEntry(new GenericCommandDescription("~", "~", "~"), SystemMessageKey.SM2.defaultText());

        String result = workflow.runWorkflowTwo().getResultMessage();

        assertThat(result).contains("Apple message.", "Zebra message.", SystemMessageKey.SM2.defaultText());
        assertThat(result.indexOf("Apple message.")).isLessThan(result.indexOf("Zebra message."));
        assertThat(result.indexOf("Zebra message.")).isLessThan(result.indexOf(SystemMessageKey.SM2.defaultText()));
    }

    @Test
    void runWorkflowTwo_ordersSameVerbWorkflowTwoByAdjectiveThenNoun() {
        addWorkflowTwoEntry(new GenericCommandDescription("look", "big", "door"), "Big door.");
        addWorkflowTwoEntry(new GenericCommandDescription("look", "big", "chest"), "Big chest.");
        addWorkflowTwoEntry(new GenericCommandDescription("look", "small", "box"), "Small box.");

        String result = workflow.runWorkflowTwo().getResultMessage();

        assertThat(result).contains("Big chest.", "Big door.", "Small box.");
        assertThat(result.indexOf("Big chest.")).isLessThan(result.indexOf("Big door."));
        assertThat(result.indexOf("Big door.")).isLessThan(result.indexOf("Small box."));
    }

    @Test
    void runWorkflowOne_executesWorkflowOneInAlphabeticalVerbOrder_regardlessOfInsertionOrder() {
        addWorkflowOneEntry(new GenericCommandDescription("zoo"), "Zoo arrival message.");
        addWorkflowOneEntry(new GenericCommandDescription("apple"), "Apple arrival message.");

        String result = workflow.runWorkflowOne().getResultMessage();

        assertThat(result).contains("Apple arrival message.", "Zoo arrival message.");
        assertThat(result.indexOf("Apple arrival message.")).isLessThan(result.indexOf("Zoo arrival message."));
    }

    @Test
    void runWorkflowOne_doesNotExecuteWorkflowTwo() {
        addWorkflowTwoEntry(new GenericCommandDescription("regular"), "Regular message.");
        addWorkflowOneEntry(new GenericCommandDescription("arrival"), "Workflow I message.");

        String result = workflow.runWorkflowOne().getResultMessage();

        assertThat(result).isEqualTo("Workflow I message.");
    }

    @Test
    void runWorkflowTwo_doesNotExecuteWorkflowOne() {
        addWorkflowTwoEntry(new GenericCommandDescription("regular"), "Regular message.");
        addWorkflowOneEntry(new GenericCommandDescription("arrival"), "Workflow I message.");

        String result = workflow.runWorkflowTwo().getResultMessage();

        assertThat(result).isEqualTo("Regular message.");
    }

    @Test
    void respondTo_triesEverySiblingSharingTheSameDescription_untilOneSucceeds() {
        // The premise the PrepositionCondition/AdverbCondition feature relies on: two authored
        // Response rows sharing the same verb+adjective+noun (e.g. "switch lamp" gated on
        // PREPOSITION on/off respectively) must both be reachable, not have the second silently
        // overwrite the first.
        GenericCommandDescription switchLamp = new GenericCommandDescription("switch", "lamp");
        Command failingSibling = mock(Command.class);
        when(failingSibling.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE));
        Command succeedingSibling = mock(Command.class);
        when(succeedingSibling.execute())
                .thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS, "The lamp is now on."));

        workflow.addResponse(switchLamp, failingSibling);
        workflow.addResponse(switchLamp, succeedingSibling);

        ExecutionResult result = workflow.respondTo(switchLamp);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEqualTo("The lamp is now on.");
    }

    @Test
    void respondTo_whenNoSiblingSucceeds_surfacesTheLastFailuresMessage() {
        GenericCommandDescription switchLamp = new GenericCommandDescription("switch", "lamp");
        Command firstSibling = mock(Command.class);
        when(firstSibling.execute())
                .thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "Not that way."));
        Command lastSibling = mock(Command.class);
        when(lastSibling.execute())
                .thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "Still not that way."));

        workflow.addResponse(switchLamp, firstSibling);
        workflow.addResponse(switchLamp, lastSibling);

        ExecutionResult result = workflow.respondTo(switchLamp);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo("Still not that way.");
    }

    // PAW: a condition that fails drops silently to the next entry. Only Responses tell the player why nothing happened.
    @Test
    void runWorkflowOne_anEntryWhoseConditionFails_printsNothing() {
        GenericCommandDescription checkPirate = new GenericCommandDescription("check", "pirate");
        workflow.addWorkflowOneEntry(checkPirate, entryWithUnmetCondition(checkPirate, "There isn't one of those here."));
        addWorkflowOneEntry(new GenericCommandDescription("jump"), "Welcome.");

        assertThat(workflow.runWorkflowOne().getResultMessage()).isEqualTo("Welcome.");
    }

    @Test
    void runWorkflowTwo_anEntryWhoseConditionFails_printsNothing() {
        GenericCommandDescription checkPirate = new GenericCommandDescription("check", "pirate");
        workflow.addWorkflowTwoEntry(checkPirate, entryWithUnmetCondition(checkPirate, "There isn't one of those here."));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEmpty();
    }

    @Test
    void runWorkflowTwo_aFailingActionStillTellsWhy() {
        GenericCommandDescription takeCoin = new GenericCommandDescription("take", "coin");
        Action failing = mock(Action.class);
        when(failing.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "It is too heavy."));
        workflow.addWorkflowTwoEntry(takeCoin, new GenericCommand(takeCoin, failing));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("It is too heavy.");
    }

    /** Entries with the same words share one chain: a later entry's failing condition must not hide the reason. */
    @Test
    void runWorkflowTwo_aFailingActionStillTellsWhy_whenALaterEntryWithTheSameWordsFailsItsCondition() {
        GenericCommandDescription takeCoin = new GenericCommandDescription("take", "coin");
        Action failing = mock(Action.class);
        when(failing.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "It is too heavy."));
        workflow.addWorkflowTwoEntry(takeCoin, new GenericCommand(takeCoin, failing));
        workflow.addWorkflowTwoEntry(takeCoin, entryWithUnmetCondition(takeCoin, "There isn't one of those here."));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("It is too heavy.");
    }

    private static GenericCommand entryWithUnmetCondition(GenericCommandDescription aDescription, String aFailureText) {
        PreCondition unmet = mock(PreCondition.class);
        when(unmet.check()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, aFailureText));
        Action message = mock(Action.class);
        GenericCommand command = new GenericCommand(aDescription, message);
        command.addPreCondition(unmet);
        return command;
    }

    private void addWorkflowTwoEntry(GenericCommandDescription aDescription, String aMessage) {
        Command command = mock(Command.class);
        when(command.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS, aMessage));
        workflow.addWorkflowTwoEntry(aDescription, command);
    }

    private void addWorkflowOneEntry(GenericCommandDescription aDescription, String aMessage) {
        Command command = mock(Command.class);
        when(command.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS, aMessage));
        workflow.addWorkflowOneEntry(aDescription, command);
    }
}
