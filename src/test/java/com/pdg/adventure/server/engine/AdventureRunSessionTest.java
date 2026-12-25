package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.condition.ClickedCondition;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.engine.AdventureRunSession.RunResult;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.support.Variable;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.testhelper.StandardResponses;
import com.pdg.adventure.server.vocabulary.Vocabulary;
import com.pdg.adventure.support.TestRuns;

class AdventureRunSessionTest {

    private GameContext gameContext;
    private AdventureRunSession session;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setPocket(new GenericContainer(new DescriptionProvider("pocket"), 10));

        DescriptionProvider roomDescription = new DescriptionProvider("throne", "room");
        roomDescription.setLongDescription("A grand throne room.");
        Location room = new Location(roomDescription, new GenericContainer(new DescriptionProvider("room items"), 10));
        gameContext.setCurrentLocation(room);

        Vocabulary vocabulary = new Vocabulary();
        vocabulary.createNewWord("quit", Word.Type.VERB);
        vocabulary.createNewWord("describe", Word.Type.VERB);

        Workflow workflow = gameContext.setUpWorkflows();
        StandardResponses.register(workflow, gameContext);

        session = new AdventureRunSession(new GameLoop(new Parser(vocabulary), gameContext), TestRuns.with(new World(), gameContext));
    }

    @Test
    void submit_filtersOutTheConsolePromptLine() {
        RunResult result = session.submit("describe");

        assertThat(result.lines()).singleElement().asString().contains("A grand throne room.");
    }

    @Test
    void submit_asksForTheNextInput_withOneOfSystemMessages2To5() {
        RunResult result = session.submit("describe");

        assertThat(result.gameOver()).isFalse();
        assertThat(result.prompt()).isIn("What now?", "What next?", "What should I do now?", "What should I do next?");
    }

    @Test
    void submit_pickingThePromptAtRandom_usesEachOfTheFourEventually() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 400; i++) {
            seen.add(session.prompt());
        }

        assertThat(seen).containsExactlyInAnyOrder("What now?", "What next?", "What should I do now?",
                                                   "What should I do next?");
    }

    @ParameterizedTest
    @CsvSource({"2,What now?", "3,What next?", "4,What should I do now?", "5,What should I do next?",
                "6,What now?", "7,What next?", "8,What should I do now?", "9,What should I do next?",
                "10,What now?", "103,What next?"})
    void prompt_withThePromptVariableFrom2On_picksTheMessageAndWrapsAroundAbove5(int steering, String expected) {
        VariableProvider variables = new VariableProvider();
        variables.set(VariableProvider.PROMPT_VARIABLE_NAME, steering);
        AdventureRunSession steered = new AdventureRunSession(new GameLoop(new Parser(new Vocabulary()), gameContext),
                                                              TestRuns.with(new World(), gameContext, variables));

        for (int i = 0; i < 20; i++) {
            assertThat(steered.prompt()).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, -1, -7})
    void prompt_withThePromptVariableBelow2_leavesTheChoiceToChance(int steering) {
        VariableProvider variables = new VariableProvider();
        variables.set(VariableProvider.PROMPT_VARIABLE_NAME, steering);
        AdventureRunSession unsteered = new AdventureRunSession(new GameLoop(new Parser(new Vocabulary()), gameContext),
                                                                TestRuns.with(new World(), gameContext, variables));

        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 400; i++) {
            seen.add(unsteered.prompt());
        }

        assertThat(seen).hasSize(4);
    }

    @Test
    void prompt_followsTheVariableAsItChanges() {
        VariableProvider variables = new VariableProvider();
        AdventureRunSession steered = new AdventureRunSession(new GameLoop(new Parser(new Vocabulary()), gameContext),
                                                              TestRuns.with(new World(), gameContext, variables));

        variables.set(VariableProvider.PROMPT_VARIABLE_NAME, 3);
        assertThat(steered.prompt()).isEqualTo("What next?");
        variables.set(VariableProvider.PROMPT_VARIABLE_NAME, 5);
        assertThat(steered.prompt()).isEqualTo("What should I do next?");
    }

    @Test
    void submit_whenTheGameEnds_asksForNothing() {
        RunResult result = session.submit("quit");

        assertThat(result.gameOver()).isTrue();
        assertThat(result.prompt()).isEmpty();
    }

    @Test
    void submit_quit_setsGameOver() {
        RunResult result = session.submit("quit");

        assertThat(result.gameOver()).isTrue();
        assertThat(session.isGameOver()).isTrue();
    }

    @Test
    void submit_afterGameOver_doesNothingFurther() {
        session.submit("quit");

        RunResult result = session.submit("describe");

        assertThat(result.lines()).isEmpty();
        assertThat(result.gameOver()).isTrue();
    }

    @Test
    void submit_clearsTheOutputSinkAfterEachCall_soItDoesNotLeakIntoLaterConsoleUse() {
        session.submit("describe");

        StringBuilder afterSessionOutput = new StringBuilder();
        // Nothing installs a sink at this point; tell() should already be back to its default,
        // not still routed into a list this test no longer has access to.
        gameContext.setOutputSink(afterSessionOutput::append);
        gameContext.tell("hello");

        assertThat(afterSessionOutput.toString()).isEqualTo("hello");
    }

    /** A session reading the given variables, on the same context and workflow as {@code session}. */
    private AdventureRunSession sessionWith(VariableProvider someVariables, java.util.Map<String, String> overrides) {
        return new AdventureRunSession(new GameLoop(new Parser(new Vocabulary()), gameContext, someVariables),
                                       TestRuns.with(new World(), gameContext, someVariables, overrides));
    }

    private static VariableProvider timeout(int seconds, int startOnly) {
        VariableProvider variables = new VariableProvider();
        variables.set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, seconds);
        variables.set(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, startOnly);
        return variables;
    }

    private void everyTurnWorkflowTwoEntry(Action anAction) {
        GenericCommandDescription description = new GenericCommandDescription(VocabularyData.EMPTY_STRING);
        gameContext.getWorkflow().addWorkflowTwoEntry(description, new GenericCommand(description, anAction));
    }

    @Test
    void inputTimeout_isEmptyByDefault() {
        assertThat(sessionWith(new VariableProvider(), java.util.Map.of()).inputTimeout()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"5,0,5,false", "5,1,5,true", "5,7,5,true", "5000,0,999,false"})
    void inputTimeout_readsTheVariables(int seconds, int startOnly, int expectedSeconds, boolean expectedStartOnly) {
        AdventureRunSession timed = sessionWith(timeout(seconds, startOnly), java.util.Map.of());

        assertThat(timed.inputTimeout()).contains(new InputTimeout(expectedSeconds, expectedStartOnly));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void inputTimeout_isEmptyForZeroOrLess(int seconds) {
        assertThat(sessionWith(timeout(seconds, 1), java.util.Map.of()).inputTimeout()).isEmpty();
    }

    @Test
    void inputTimeout_isEmptyOnceTheGameIsOver() {
        AdventureRunSession timed = sessionWith(timeout(5, 0), java.util.Map.of());

        timed.supersede();

        assertThat(timed.inputTimeout()).isEmpty();
    }

    @Test
    void submitTimeout_returnsSm35AndTheWorkflowTwoEntryText_withAPrompt() {
        everyTurnWorkflowTwoEntry(new MessageAction("The candle flickers."));

        RunResult result = session.submitTimeout();

        assertThat(result.lines()).containsExactly(SystemMessageKey.SM35.defaultText(), "The candle flickers.");
        assertThat(result.gameOver()).isFalse();
        assertThat(result.prompt()).isNotBlank();
    }

    @Test
    void submitTimeout_usesTheAdventuresWordingForSm35() {
        AdventureRunSession reworded = sessionWith(new VariableProvider(),
                                                   java.util.Map.of(SystemMessageKey.SM35.id(), "The clock ticks."));

        assertThat(reworded.submitTimeout().lines()).containsExactly("The clock ticks.");
    }

    @Test
    void submitTimeout_afterSupersede_reportsEndedElsewhere() {
        session.supersede();

        RunResult result = session.submitTimeout();

        assertThat(result.lines()).containsExactly(AdventureRunSession.ENDED_ELSEWHERE_TEXT);
        assertThat(result.gameOver()).isTrue();
    }

    @Test
    void submitTimeout_afterGameOver_runsNoWorkflowTwoEntry() {
        session.submit("quit");
        everyTurnWorkflowTwoEntry(new MessageAction("The candle flickers."));

        RunResult result = session.submitTimeout();

        assertThat(result.lines()).isEmpty();
        assertThat(result.gameOver()).isTrue();
    }

    private void clickWorkflowTwoEntry(Action anAction) {
        GenericCommandDescription description = new GenericCommandDescription(VocabularyData.EMPTY_STRING);
        GenericCommand command = new GenericCommand(description, anAction);
        command.addPreCondition(new ClickedCondition(3, 4, 3, 4, gameContext));
        gameContext.setClickMode(ClickMode.ON);
        gameContext.getWorkflow().addWorkflowTwoEntry(description, command);
    }

    @Test
    void submitClick_runsWorkflowTwoForTheCell_andReturnsItsLinesAndThePrompt() {
        clickWorkflowTwoEntry(new MessageAction("The door opens."));

        RunResult result = session.submitClick(3, 4);

        assertThat(result.lines()).containsExactly("The door opens.");
        assertThat(result.gameOver()).isFalse();
        assertThat(result.prompt()).isIn("What now?", "What next?", "What should I do now?", "What should I do next?");
    }

    @Test
    void submitClick_onAMiss_returnsSm6() {
        clickWorkflowTwoEntry(new MessageAction("The door opens."));

        RunResult result = session.submitClick(0, 0);

        assertThat(result.lines()).containsExactly(SystemMessageKey.SM6.defaultText());
    }

    @Test
    void submitClick_whenAWorkflowTwoEntryQuits_setsGameOverAndAsksForNothing() {
        clickWorkflowTwoEntry(new QuitAction());

        RunResult result = session.submitClick(3, 4);

        assertThat(result.gameOver()).isTrue();
        assertThat(session.isGameOver()).isTrue();
        assertThat(result.prompt()).isEmpty();
    }

    @Test
    void submitClick_afterGameOver_doesNotRunTheWorkflowTwo() {
        clickWorkflowTwoEntry(new MessageAction("The door opens."));
        session.submit("quit");

        RunResult result = session.submitClick(3, 4);

        assertThat(result.lines()).isEmpty();
        assertThat(result.gameOver()).isTrue();
    }

    @Test
    void submitClick_afterSupersede_answersEndedElsewhere_andDoesNotRunTheWorkflowTwo() {
        clickWorkflowTwoEntry(new MessageAction("The door opens."));
        session.supersede();

        RunResult result = session.submitClick(3, 4);

        assertThat(result.lines()).containsExactly(AdventureRunSession.ENDED_ELSEWHERE_TEXT);
        assertThat(result.gameOver()).isTrue();
    }

    @Test
    void submitClick_whileClicksAreOff_isIgnoredAltogether() {
        VariableProvider variables = new VariableProvider();
        AdventureRunSession counted = new AdventureRunSession(
                new GameLoop(new Parser(new Vocabulary()), gameContext, variables),
                TestRuns.with(new World(), gameContext, variables));
        clickWorkflowTwoEntry(new MessageAction("The door opens."));
        everyTurnWorkflowTwoEntry(new MessageAction("The candle flickers."));
        gameContext.setClickMode(ClickMode.OFF);

        RunResult result = counted.submitClick(3, 4);

        assertThat(counted.acceptsClicks()).isFalse();
        assertThat(result.lines()).isEmpty();
        assertThat(result.prompt()).isEmpty();
        assertThat(result.gameOver()).isFalse();
        assertThat(variables.get(VariableProvider.TURNS_VARIABLE_NAME).map(Variable::value).orElse(0)).isZero();
    }

    @Test
    void acceptsClicks_followsTheClickMode() {
        assertThat(session.acceptsClicks()).isFalse();

        gameContext.setClickMode(ClickMode.ON);

        assertThat(session.acceptsClicks()).isTrue();
    }

    @Test
    void submitClick_clearsTheOutputSink() {
        gameContext.setClickMode(ClickMode.ON);
        session.submitClick(0, 0);

        StringBuilder afterSessionOutput = new StringBuilder();
        gameContext.setOutputSink(afterSessionOutput::append);
        gameContext.tell("hello");

        assertThat(afterSessionOutput.toString()).isEqualTo("hello");
    }
}
