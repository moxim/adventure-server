package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.TurnsAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.condition.NotCondition;
import com.pdg.adventure.server.condition.PrepositionCondition;
import com.pdg.adventure.server.condition.TimeoutCondition;
import com.pdg.adventure.server.exception.UnresolvedReferenceException;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** A timeout through the real Workflow and GameLoop: SM35, then Workflow II only; no turn. */
class TimeoutGameLoopTest {

    private final List<String> told = new ArrayList<>();
    private final VariableProvider variables = new VariableProvider();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        // As AdventureRunSession does: blank lines are not shown.
        gameContext.setOutputSink(line -> {
            if (line != null && !line.isBlank()) {
                told.add(line);
            }
        });
        gameContext.setPocket(new GenericContainer(new DescriptionProvider("pocket"), 10));
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("throne", "room"),
                                                    new GenericContainer(new DescriptionProvider("room items"), 10)));
        workflow = gameContext.setUpWorkflows();
        variables.set(VariableProvider.TURNS_VARIABLE_NAME, 0);
        Vocabulary vocabulary = new Vocabulary();
        vocabulary.createNewWord("wait", Word.Type.VERB);
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, variables);
    }

    private int turns() {
        return variables.get(VariableProvider.TURNS_VARIABLE_NAME).orElseThrow().value();
    }

    /** A Workflow II entry (empty verb) with the given preconditions, telling the message when it applies. */
    private void workflowTwoEntry(String aMessage, PreCondition... somePreconditions) {
        workflowTwoEntry(new MessageAction(aMessage), somePreconditions);
    }

    private void workflowTwoEntry(Action anAction, PreCondition... somePreconditions) {
        GenericCommandDescription description = new GenericCommandDescription(VocabularyData.EMPTY_STRING);
        GenericCommand command = new GenericCommand(description, anAction);
        for (PreCondition precondition : somePreconditions) {
            command.addPreCondition(precondition);
        }
        workflow.addWorkflowTwoEntry(description, command);
    }

    private TimeoutCondition timeout() {
        return new TimeoutCondition(gameContext);
    }

    @Test
    void timeout_tellsSm35_thenWhatTheWorkflowTwoSay() {
        workflowTwoEntry("The candle flickers.", timeout());

        assertThat(gameLoop.processTimeout()).isEqualTo(GameLoop.CommandOutcome.CONTINUE);

        assertThat(told).containsExactly(SystemMessageKey.SM35.defaultText(), "The candle flickers.");
    }

    @Test
    void timeout_countsAsATurn_beforeWorkflowTwoRuns() {
        workflowTwoEntry(new TurnsAction(variables), timeout());

        gameLoop.processTimeout();
        gameLoop.processCommand("wait");

        assertThat(told).element(1).asString().startsWith("You have taken 1 turn");
        assertThat(turns()).isEqualTo(2);
    }

    @Test
    void timeout_doesNotSeeTheLastTypedCommand() {
        gameContext.setCurrentPreposition("on");
        workflowTwoEntry("Switched on.", new PrepositionCondition("on", gameContext));

        gameLoop.processTimeout();

        assertThat(told).containsExactly(SystemMessageKey.SM35.defaultText());
    }

    @Test
    void notTimeout_keepsAWorkflowTwoEntryToTypedTurns() {
        workflowTwoEntry("Tick.", new NotCondition(timeout()));

        gameLoop.processTimeout();
        assertThat(told).doesNotContain("Tick.");

        gameLoop.processCommand("wait");
        assertThat(told).contains("Tick.");
    }

    @Test
    void timeout_isOverAfterTheRun() {
        workflowTwoEntry("The candle flickers.", timeout());

        gameLoop.processTimeout();

        assertThat(gameContext.isTimeout()).isFalse();
    }

    @Test
    void timeout_whenAWorkflowTwoEntryQuits_returnsQuitAndEndsTheTimeout() {
        workflowTwoEntry(new QuitAction(), timeout());

        GameLoop.CommandOutcome outcome = gameLoop.processTimeout();

        assertThat(outcome).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(gameContext.isTimeout()).isFalse();
    }

    @Test
    void timeout_whenAWorkflowTwoEntryThrows_letsTheExceptionThroughAndEndsTheTimeout() {
        Action broken = mock(Action.class);
        when(broken.execute()).thenThrow(new UnresolvedReferenceException("No such place."));
        workflowTwoEntry(broken, timeout());

        assertThatThrownBy(gameLoop::processTimeout).isInstanceOf(UnresolvedReferenceException.class);

        assertThat(gameContext.isTimeout()).isFalse();
    }
}
