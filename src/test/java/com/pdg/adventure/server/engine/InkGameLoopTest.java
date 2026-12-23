package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.action.AbstractAction;
import com.pdg.adventure.server.action.InkAction;
import com.pdg.adventure.server.action.LookAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.engine.FontMarkup.Segment;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** What a player reads, and in which colour, when an Ink runs somewhere in a turn. */
class InkGameLoopTest {

    private static final GameColour RED = new GameColour("#FF0000");

    private final StringBuilder told = new StringBuilder();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(line -> told.append(line).append('\n'));
        gameContext.setPocket(new GenericContainer(new DescriptionProvider("pocket"), 10));
        DescriptionProvider room = new DescriptionProvider("throne", "room");
        room.setLongDescription("You are in the throne room.");
        gameContext.setCurrentLocation(
                new Location(room, new GenericContainer(new DescriptionProvider("room items"), 10)));

        Vocabulary vocabulary = new Vocabulary();
        vocabulary.createNewWord("wave", Word.Type.VERB);
        vocabulary.createNewWord("look", Word.Type.VERB);

        workflow = gameContext.setUpWorkflows();
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, new VariableProvider());
    }

    private static GenericCommand command(String aVerb, Action... someActions) {
        GenericCommand command = new GenericCommand(new GenericCommandDescription(aVerb));
        List.of(someActions).forEach(command::addAction);
        return command;
    }

    private void respond(String aVerb, Action... someActions) {
        workflow.addResponse(new GenericCommandDescription(aVerb), command(aVerb, someActions));
    }

    private InkAction red() {
        return new InkAction(RED, gameContext);
    }

    private List<Segment> type(String aLine) {
        gameLoop.processCommand(aLine);
        return FontMarkup.split(told.toString().stripTrailing());
    }

    private static Segment text(String aText, GameColour anInk) {
        return new Segment(aText, AdventureFont.DEFAULT, anInk);
    }

    @Test
    void messageInkMessage_changesTheColourInBetween() {
        respond("wave", new MessageAction("before"), red(), new MessageAction("after"));

        assertThat(type("wave")).containsExactly(text("before", null), text("after", RED));
    }

    @Test
    void inkInWorkflowOne_coloursWhatFollowsTheDescription() {
        respond("look", new LookAction(gameContext));
        workflow.addWorkflowOneEntry(new GenericCommandDescription("a"),
                                     command("a", red(), new MessageAction("A chill runs down your spine.")));

        List<Segment> segments = type("look");

        assertThat(segments).hasSize(2);
        assertThat(segments.getFirst().text()).startsWith("You are in the throne room.");
        assertThat(segments.getFirst().ink()).isNull();
        assertThat(segments.getLast()).isEqualTo(text("A chill runs down your spine.", RED));
    }

    @Test
    void inkInWorkflowTwo_coloursTheEntriesAfterIt_withoutTheSeparatingSpace() {
        respond("wave", new MessageAction("You wave."));
        workflow.addWorkflowTwoEntry(new GenericCommandDescription("a"), command("a", red()));
        workflow.addWorkflowTwoEntry(new GenericCommandDescription("b"), command("b", new MessageAction("It rains.")));

        assertThat(type("wave")).containsExactly(text("You wave.", null), text("It rains.", RED));
    }

    @Test
    void inkInASubWorkflow_coloursTheTextAfterTheCall() {
        workflow.addSubWorkflowEntry("t", new GenericCommandDescription("wave"), command("wave", red()));
        respond("wave", new MessageAction("before"), new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                return workflow.call("t", new GenericCommandDescription("wave"));
            }
        }, new MessageAction("after"));

        assertThat(type("wave")).containsExactly(text("before", null), text("after", RED));
    }

    @Test
    void inkAlone_tellsNoVisibleText() {
        respond("wave", red());

        assertThat(type("wave")).isEmpty();
        assertThat(gameContext.getInk()).isEqualTo(RED);
    }

    @Test
    void inkBeforeAFailingAction_isKeptInTheContext_thoughItsMarkerIsLost() {
        respond("wave", red(), new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                return new CommandExecutionResult(ExecutionResult.State.FAILURE, "Your arm hurts.");
            }
        });

        assertThat(type("wave")).containsExactly(text("Your arm hurts.", null));
        assertThat(gameContext.getInk()).isEqualTo(RED);
    }

    /** The text of a turn that begins in red, with the question behind it as the run view adds it. */
    private List<Segment> typeAgain(String aLine) {
        told.setLength(0);
        gameLoop.processCommand(aLine);
        return FontMarkup.split(told + "What now?", RED);
    }

    @Test
    void theSameInkInWorkflowOneAgain_leavesNoEmptyLine_theTextIsAsWithoutAnInk() {
        respond("look", new LookAction(gameContext));
        String withoutInk = typeAgain("look").getFirst().text();
        workflow.addWorkflowOneEntry(new GenericCommandDescription("a"), command("a", red()));
        type("look");

        // a line break at the very start goes whenever there is a marker, as for fonts
        assertThat(typeAgain("look")).containsExactly(text(withoutInk.stripLeading(), RED));
    }

    @Test
    void theSameInkInWorkflowTwoAgain_leavesNoLeadingSpace() {
        respond("wave", new MessageAction("You wave."));
        workflow.addWorkflowTwoEntry(new GenericCommandDescription("a"), command("a", red()));
        workflow.addWorkflowTwoEntry(new GenericCommandDescription("b"), command("b", new MessageAction("It rains.")));
        type("wave");

        assertThat(typeAgain("wave")).containsExactly(text("You wave.\nIt rains.\nWhat now?", RED));
    }
}
