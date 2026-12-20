package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.action.CallAction;
import com.pdg.adventure.server.action.LookAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.MovePlayerAction;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.action.SpeakAction;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** Whatever a turn said before it quits is told, then the farewell. */
class QuitGameLoopTest {

    private static final String GOODBYE = SystemMessageKey.SM14.defaultText();

    private final List<String> told = new ArrayList<>();
    private final VariableProvider variables = new VariableProvider();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;
    private GenericContainer roomItems;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(text -> told.addAll(text.lines().filter(line -> !line.isBlank()).toList()));
        gameContext.setPocket(new GenericContainer(new DescriptionProvider("pocket"), 10));
        roomItems = new GenericContainer(new DescriptionProvider("room"), 10);
        gameContext.setCurrentLocation(location("room", roomItems));

        Vocabulary vocabulary = new Vocabulary();
        for (String verb : List.of("leave", "say", "jump")) {
            vocabulary.createNewWord(verb, Word.Type.VERB);
        }
        vocabulary.createNewWord("cat", Word.Type.NOUN);
        workflow = gameContext.setUpWorkflows();
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, variables);
    }

    @Test
    void messageBeforeQuitInTheSameCommand() {
        respond(new MessageAction("Farewell!"), new MessageAction("Come back soon."), new QuitAction());

        assertQuits("Farewell!", "Come back soon.", GOODBYE);
    }

    @Test
    void earlierEntryWithTheSameWords() {
        respond(new MessageAction("The bus arrives."));
        respond(new QuitAction());

        assertQuits("The bus arrives.", GOODBYE);
    }

    @Test
    void quitAlone_saysOnlyGoodbye() {
        respond(new QuitAction());

        assertQuits(GOODBYE);
    }

    @Test
    void workflowTwo_keepsTheAnswerAndTheEarlierEntries() {
        respond(new MessageAction("OK."));
        workflow.addWorkflowTwoEntry(words("a"), command(words("a"), new MessageAction("The bus arrives.")));
        workflow.addWorkflowTwoEntry(words("b"), command(words("b"), new MessageAction("You win."), new QuitAction()));

        assertThat(gameLoop.processCommand("leave")).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsExactly("OK.", "The bus arrives. You win.", GOODBYE);
    }

    @Test
    void subWorkflow_keepsWhatTheCallerAndItsEntriesSaid() {
        GenericCommandDescription leave = words("leave");
        workflow.addSubWorkflowEntry("end", leave, command(leave, new MessageAction("The bus arrives.")));
        workflow.addSubWorkflowEntry("end", leave, command(leave, new MessageAction("You win."), new QuitAction()));
        respond(new MessageAction("Well..."), new CallAction("end", gameContext));

        assertQuits("Well...", "The bus arrives.", "You win.", GOODBYE);
    }

    @Test
    void arriving_describesThePlaceFirst() {
        quitInWorkflowOne();
        Location stop = location("stop", new GenericContainer(new DescriptionProvider("stop"), 10));
        respond(new MovePlayerAction(stop, gameContext, variables));

        assertThat(gameLoop.processCommand("leave")).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told.getFirst()).contains("the stop, described");
        assertThat(told).endsWith("You win.", GOODBYE);
    }

    @Test
    void looking_describesThePlaceFirst() {
        quitInWorkflowOne();
        respond(new LookAction(gameContext));

        assertThat(gameLoop.processCommand("leave")).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told.getFirst()).contains("the room, described");
        assertThat(told).endsWith("You win.", GOODBYE);
    }

    @Test
    void characterOrderedToEndTheGame_answersInItsName() {
        Item cat = new Item(new DescriptionProvider("cat"), false);
        GenericCommandProvider orders = new GenericCommandProvider();
        orders.addCommand(command(words("jump"), new MessageAction("Hop.")));
        orders.addCommand(command(words("leave"), new MessageAction("Bye, human."), new QuitAction()));
        cat.setOrders(orders);
        roomItems.setContents(new ArrayList<>(List.of(cat)));
        GenericCommandDescription say = new GenericCommandDescription("say", "", VocabularyData.WILDCARD_NOUN);
        workflow.addResponse(say, command(say, new SpeakAction(gameContext, Map.of(cat.getId(), cat))));

        assertThat(gameLoop.processCommand("say cat \"jump. leave\"")).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsExactly("The cat says: \"Hop.\"", "The cat says: \"Bye, human.\"", GOODBYE);
    }

    @Test
    void timeoutAndClick_keepTheTexts() {
        workflow.addWorkflowTwoEntry(words("a"), command(words("a"), new MessageAction("Too late."), new QuitAction()));

        assertThat(gameLoop.processTimeout()).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsExactly(SystemMessageKey.SM35.defaultText(), "Too late.", GOODBYE);

        told.clear();
        assertThat(gameLoop.processClick(1, 1)).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsExactly("Too late.", GOODBYE);
    }

    private void assertQuits(String... someLines) {
        assertThat(gameLoop.processCommand("leave")).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsExactly(someLines);
    }

    private void quitInWorkflowOne() {
        workflow.addWorkflowOneEntry(words("a"), command(words("a"), new MessageAction("You win."), new QuitAction()));
    }

    private void respond(Action... someActions) {
        workflow.addResponse(words("leave"), command(words("leave"), someActions));
    }

    private static GenericCommandDescription words(String aVerb) {
        return new GenericCommandDescription(aVerb);
    }

    private static GenericCommand command(GenericCommandDescription someWords, Action... someActions) {
        GenericCommand command = new GenericCommand(someWords);
        for (Action action : someActions) {
            command.addAction(action);
        }
        return command;
    }

    private static Location location(String aName, GenericContainer someItems) {
        DescriptionProvider description = new DescriptionProvider(aName);
        description.setShortDescription("the " + aName + ", described");
        description.setLongDescription("the " + aName + ", described");
        Location location = new Location(description, someItems);
        location.setLight(50);
        return location;
    }
}
