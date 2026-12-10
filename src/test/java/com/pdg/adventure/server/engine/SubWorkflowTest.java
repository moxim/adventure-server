package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static com.pdg.adventure.server.engine.ExitActionWorkflowTest.entry;
import static com.pdg.adventure.server.engine.ExitActionWorkflowTest.failing;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.BreakAction;
import com.pdg.adventure.server.action.ExitAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

class SubWorkflowTest {
    private static final String NL = System.lineSeparator();
    private static final String ANY = VocabularyData.WILDCARD_NOUN;

    private final Workflow workflow = new Workflow();

    private static GenericCommandDescription words(String aVerb, String aNoun) {
        return new GenericCommandDescription(aVerb, "", aNoun);
    }

    private void table(String aVerb, String aNoun, Action... someActions) {
        workflow.addSubWorkflowEntry("t", words(aVerb, aNoun), entry(words(aVerb, aNoun), someActions));
    }

    private Action callingTable(String aVerb, String aNoun) {
        Action action = mock(Action.class);
        when(action.execute()).thenAnswer(_ -> workflow.call("t", words(aVerb, aNoun)));
        return action;
    }

    private String called(String aVerb, String aNoun) {
        return workflow.call("t", words(aVerb, aNoun)).getResultMessage();
    }

    private void workflowTwo(Action anAction) {
        workflow.addWorkflowTwoEntry(words("go", "north"), entry(words("go", "north"), anAction));
    }

    @Test
    void matching_runsExactAndWildcardEntries_inListOrder() {
        table("turn", ANY, new MessageAction("first"));
        table("turn", "dial", new MessageAction("second"));
        table("push", "dial", new MessageAction("no"));

        assertThat(called("turn", "dial")).isEqualTo("first" + NL + "second");
    }

    @Test
    void matching_comparesTheAdjective() {
        addEntry(new GenericCommandDescription("turn", "red", "dial"), "exact");
        addEntry(new GenericCommandDescription("turn", "blue", "dial"), "no");
        addEntry(new GenericCommandDescription("turn", "red", ANY), "any red thing");
        addEntry(new GenericCommandDescription("turn", "blue", ANY), "no");
        addEntry(new GenericCommandDescription("turn", "", ANY), "anything");
        addEntry(new GenericCommandDescription("turn", "", "dial"), "no");

        String message = workflow.call("t", new GenericCommandDescription("turn", "red", "dial")).getResultMessage();

        assertThat(message).isEqualTo("exact" + NL + "any red thing" + NL + "anything");
    }

    private void addEntry(GenericCommandDescription someWords, String aMessage) {
        workflow.addSubWorkflowEntry("t", someWords, entry(someWords, new MessageAction(aMessage)));
    }

    @Test
    void matching_ignoresAnEntryWithoutVerb() {
        table("", "", new MessageAction("no"));

        assertThat(called("turn", "dial")).isEmpty();
        assertThat(called("", "")).isEmpty();
    }

    @Test
    void fromWorkflowTwo_everyEntryRuns() {
        table("turn", "dial", new MessageAction("first"));
        table("", "", new MessageAction("second"));
        workflowTwo(callingTable("go", "north"));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("first" + NL + "second");
    }

    @Test
    void exit_leavesTheTable() {
        table("a", "", new MessageAction("one"), new ExitAction());
        table("a", "", new MessageAction("two"));

        assertThat(called("a", "")).isEqualTo("one");
    }

    @Test
    void aFailingAction_endsTheTable_butTheCallSucceeds() {
        table("a", "", failing("no"));
        table("a", ANY, new MessageAction("two"));

        ExecutionResult result = workflow.call("t", words("a", ""));

        assertThat(result.getResultMessage()).isEqualTo("no");
        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void anUnmetPrecondition_skipsOnlyItsEntry() {
        PreCondition unmet = mock(PreCondition.class);
        when(unmet.check()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "not here"));
        GenericCommand blocked = entry(words("a", ""), new MessageAction("one"));
        blocked.addPreCondition(unmet);
        workflow.addSubWorkflowEntry("t", words("a", ""), blocked);
        table("a", "", new MessageAction("two"));

        assertThat(called("a", "")).isEqualTo("two");
    }

    @Test
    void break_skipsLaterEntriesWithTheSameWords_only() {
        table("a", "x", new MessageAction("one"), new BreakAction());
        table("a", "x", new MessageAction("no"));
        table("a", ANY, new MessageAction("two"));

        assertThat(called("a", "x")).isEqualTo("one" + NL + "two");
    }

    @Test
    void aSelfCall_stopsAtTheDepthLimit() {
        Action callingItself = callingTable("a", "");
        table("", "", callingItself);
        workflowTwo(callingTable("a", ""));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo(SystemMessageKey.SM83.defaultText());
        verify(callingItself, times(10)).execute();
    }

    @Test
    void anException_restoresModeAndDepth() {
        Action quitting = mock(Action.class);
        when(quitting.execute()).thenThrow(new QuitException());
        table("a", "", quitting);
        table("b", "", new MessageAction("no"));
        workflowTwo(callingTable("go", "north"));
        for (int i = 0; i <= Workflow.MAX_CALL_DEPTH; i++) {
            assertThatThrownBy(workflow::runWorkflowTwo).isInstanceOf(QuitException.class);
        }
        table("c", "", new MessageAction("ok"));

        assertThat(called("c", "")).isEqualTo("ok");
    }

    @Test
    void whileMatchingWords_insideWorkflowTwo_matchesAgain() {
        table("a", "", new MessageAction("yes"));
        table("b", "", new MessageAction("no"));
        Action speaking = mock(Action.class);
        when(speaking.execute()).thenAnswer(
                _ -> workflow.whileMatchingWords(() -> workflow.call("t", words("a", ""))));
        workflowTwo(speaking);

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("yes");
    }

    @Test
    void afterWorkflowOne_wordsMatchAgain() {
        table("a", "", new MessageAction("yes"));
        table("b", "", new MessageAction("no"));
        workflow.addWorkflowOneEntry(words("go", ""), entry(words("go", ""), callingTable("a", "")));

        assertThat(workflow.runWorkflowOne().getResultMessage()).isEqualTo("yes" + NL + "no");
        assertThat(called("a", "")).isEqualTo("yes");
    }

    @Test
    void anUnknownTable_doesNothing() {
        ExecutionResult result = workflow.call("nope", words("a", ""));

        assertThat(result.getResultMessage()).isEmpty();
        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }
}
