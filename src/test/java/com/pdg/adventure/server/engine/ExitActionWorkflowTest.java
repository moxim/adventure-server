package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.action.ExitAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;

class ExitActionWorkflowTest {
    private final Workflow workflow = new Workflow();

    private static GenericCommand entry(GenericCommandDescription someWords, Action... someActions) {
        GenericCommand command = new GenericCommand(someWords);
        for (Action action : someActions) {
            command.addAction(action);
        }
        return command;
    }

    private void workflowTwo(String aVerb, Action... someActions) {
        GenericCommandDescription words = new GenericCommandDescription(aVerb);
        workflow.addWorkflowTwoEntry(words, entry(words, someActions));
    }

    private static Action failing(String aMessage) {
        Action action = mock(Action.class);
        when(action.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, aMessage));
        return action;
    }

    @Test
    void exit_skipsLaterActionsAndLaterEntries() {
        workflowTwo("alpha", new MessageAction("one"), new ExitAction(), new MessageAction("never"));
        workflowTwo("beta", new MessageAction("two"));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("one");
    }

    @Test
    void exit_inAResponse_skipsTheLaterRowsWithTheSameWords() {
        GenericCommandDescription words = new GenericCommandDescription("wait");
        workflow.addResponse(words, entry(words, new MessageAction("one"), new ExitAction()));
        workflow.addResponse(words, entry(words, new MessageAction("two")));

        assertThat(workflow.respondTo(words).getResultMessage()).isEqualTo("one");
    }

    @Test
    void aFailingAction_inWorkflowTwo_stillRunsTheLaterEntries() {
        workflowTwo("alpha", failing("no"));
        workflowTwo("beta", new MessageAction("two"));

        assertThat(workflow.runWorkflowTwo().getResultMessage()).isEqualTo("no two");
    }
}
