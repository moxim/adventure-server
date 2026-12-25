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
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.MovePlayerAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.action.TurnsAction;
import com.pdg.adventure.server.condition.ClickedCondition;
import com.pdg.adventure.server.condition.NotCondition;
import com.pdg.adventure.server.condition.PrepositionCondition;
import com.pdg.adventure.server.exception.UnresolvedReferenceException;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** A click on the picture through the real Workflow and GameLoop: Workflow II only, hit or miss, SM6, turns. */
class ClickGameLoopTest {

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
        gameLoop = new GameLoop(new Parser(new Vocabulary()), gameContext, variables);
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

    private ClickedCondition clicked(int x, int y) {
        return new ClickedCondition(x, y, x, y, gameContext);
    }

    @Test
    void click_anywhereInTheArea_runsTheActions_andOutsideItIsNotUnderstood() {
        workflowTwoEntry("The door opens.", new ClickedCondition(3, 4, 5, 8, gameContext));

        gameLoop.processClick(3, 4);
        gameLoop.processClick(4, 6);
        gameLoop.processClick(5, 8);
        assertThat(told).containsExactly("The door opens.", "The door opens.", "The door opens.");

        told.clear();
        gameLoop.processClick(6, 8);
        assertThat(told).isNotEmpty().doesNotContain("The door opens.");
    }

    @Test
    void click_onTheCell_runsTheActionsAndCountsATurn() {
        workflowTwoEntry("The door opens.", clicked(3, 4));

        GameLoop.CommandOutcome outcome = gameLoop.processClick(3, 4);

        assertThat(outcome).isEqualTo(GameLoop.CommandOutcome.CONTINUE);
        assertThat(told).containsExactly("The door opens.");
        assertThat(turns()).isEqualTo(1);
    }

    @Test
    void click_onTheCell_whenAnActionFails_isStillAHit_andTellsTheFailureInsteadOfSm6() {
        Action failing = mock(Action.class);
        when(failing.execute()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "The door is stuck."));
        workflowTwoEntry(failing, clicked(3, 4));

        gameLoop.processClick(3, 4);

        assertThat(told).containsExactly("The door is stuck.");
        assertThat(turns()).isEqualTo(1);
    }

    @Test
    void click_countsTheTurnBeforeTheWorkflowTwoRun_soATurnsActionShowsIt() {
        workflowTwoEntry(new TurnsAction(variables), clicked(3, 4));

        gameLoop.processClick(3, 4);

        assertThat(String.join(" ", told)).contains("1 turn");
    }

    @Test
    void click_everyClickCountsATurn_hitOrMiss() {
        workflowTwoEntry("The door opens.", clicked(3, 4));

        gameLoop.processClick(3, 4);
        gameLoop.processClick(5, 5);
        gameLoop.processClick(0, 0);

        assertThat(turns()).isEqualTo(3);
    }

    @Test
    void click_onAnotherCell_tellsSm6AndStillCountsATurn() {
        workflowTwoEntry("The door opens.", clicked(3, 4));

        gameLoop.processClick(5, 5);

        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText());
        assertThat(turns()).isEqualTo(1);
    }

    @Test
    void click_whenTheClickedWorkflowTwoEntryHasAFailingOtherGuard_isAMiss() {
        PreCondition failing = mock(PreCondition.class);
        when(failing.check()).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE));
        workflowTwoEntry("The door opens.", clicked(3, 4), failing);

        gameLoop.processClick(3, 4);

        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText());
        assertThat(turns()).isEqualTo(1);
    }

    @Test
    void click_withOnlyANotClickedWorkflowTwoEntryMatching_isAMiss() {
        workflowTwoEntry("Not there.", new NotCondition(clicked(0, 0)));

        gameLoop.processClick(3, 4);

        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText(), "Not there.");
        assertThat(turns()).isEqualTo(1);
    }

    @Test
    void click_alsoRunsWorkflowTwoWithoutClicked_andTheirMessageFollowsSm6OnAMiss() {
        workflowTwoEntry("Time passes.");

        gameLoop.processClick(1, 1);

        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText(), "Time passes.");
    }

    @Test
    void click_onAHit_tellsTheWorkflowTwoEntryMessagesAndNoSm6() {
        workflowTwoEntry("Time passes.");
        workflowTwoEntry("The door opens.", clicked(3, 4));

        gameLoop.processClick(3, 4);

        assertThat(told).doesNotContain(SystemMessageKey.SM6.defaultText());
        assertThat(String.join(" ", told)).contains("Time passes.").contains("The door opens.");
    }

    @Test
    void click_doesNotSeeTheLastTypedCommand() {
        gameContext.setCurrentPreposition("on");
        workflowTwoEntry("Switched on.", new PrepositionCondition("on", gameContext));

        gameLoop.processClick(3, 4);

        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText());
    }

    @Test
    void click_endsWithTheClickCleared_afterHitAndAfterMiss() {
        workflowTwoEntry("The door opens.", clicked(3, 4));

        gameLoop.processClick(3, 4);
        assertThat(gameContext.isClickWithin(3, 4, 3, 4)).isFalse();
        assertThat(gameContext.isClickHandled()).isFalse();

        gameLoop.processClick(5, 5);
        assertThat(gameContext.isClickWithin(5, 5, 5, 5)).isFalse();
    }

    @Test
    void typedTurnAfterAClick_neverSeesClickedAsTrue() {
        workflowTwoEntry("The door opens.", clicked(3, 4));
        gameLoop.processClick(3, 4);

        assertThat(clicked(3, 4).check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        told.clear();
        gameLoop.processCommand("anything");
        assertThat(told).doesNotContain("The door opens.");
    }

    @Test
    void click_whenAWorkflowTwoEntryQuits_returnsQuitAndClearsTheClick() {
        workflowTwoEntry(new QuitAction(), clicked(3, 4));

        GameLoop.CommandOutcome outcome = gameLoop.processClick(3, 4);

        assertThat(outcome).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(gameContext.isClickWithin(3, 4, 3, 4)).isFalse();
    }

    @Test
    void click_whenAWorkflowTwoEntryThrows_letsTheExceptionThroughAndClearsTheClick() {
        Action broken = mock(Action.class);
        when(broken.execute()).thenThrow(new UnresolvedReferenceException("No such place."));
        workflowTwoEntry(broken, clicked(3, 4));

        assertThatThrownBy(() -> gameLoop.processClick(3, 4)).isInstanceOf(UnresolvedReferenceException.class);

        assertThat(gameContext.isClickWithin(3, 4, 3, 4)).isFalse();
    }

    @Test
    void click_onTheDoor_movesThePlayer_andAMissLeavesThemWhereTheyAre() {
        Location start = gameContext.getCurrentLocation();
        DescriptionProvider cellarDescription = new DescriptionProvider("cellar", "room");
        cellarDescription.setLongDescription("A damp cellar.");
        Location cellar = new Location(cellarDescription, new GenericContainer(new DescriptionProvider("cellar items"), 10));
        workflowTwoEntry(new MovePlayerAction(cellar, gameContext, variables), clicked(3, 4));

        gameLoop.processClick(5, 5);
        assertThat(gameContext.getCurrentLocation()).isSameAs(start);
        assertThat(told).containsExactly(SystemMessageKey.SM6.defaultText());

        told.clear();
        gameLoop.processClick(3, 4);
        assertThat(gameContext.getCurrentLocation()).isSameAs(cellar);
        assertThat(String.join(" ", told)).contains("A damp cellar.").doesNotContain(SystemMessageKey.SM6.defaultText());
        assertThat(turns()).isEqualTo(2);
    }
}
