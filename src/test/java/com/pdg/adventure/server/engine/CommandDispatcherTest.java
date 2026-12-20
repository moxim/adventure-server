package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** Who answers a command: the place and the pocket, then the Responses; for a character, its orders. */
class CommandDispatcherTest {

    private static final GenericCommandDescription TAKE_LAMP = new GenericCommandDescription("take", "lamp");

    private GameContext gameContext;
    private Workflow workflow;
    private Location room;
    private CommandDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setPocket(new GenericContainer(new DescriptionProvider("pocket"), 10));
        room = new Location(new DescriptionProvider("room"),
                            new GenericContainer(new DescriptionProvider("room items"), 10));
        gameContext.setCurrentLocation(room);
        workflow = gameContext.setUpWorkflows();
        dispatcher = new CommandDispatcher(gameContext);
    }

    @Test
    void aCommandOfTheLocation_winsOverAResponse() {
        room.addCommand(saying(TAKE_LAMP, "the place"));
        workflow.addResponse(TAKE_LAMP, saying(TAKE_LAMP, "the Response"));

        assertThat(dispatcher.dispatch(TAKE_LAMP).getResultMessage()).isEqualTo("the place");
    }

    @Test
    void withoutALocalCommand_theResponseAnswers() {
        GenericCommandDescription takeAny = new GenericCommandDescription("take", VocabularyData.WILDCARD_NOUN);
        workflow.addResponse(takeAny, saying(takeAny, "the Response"));

        ExecutionResult result = dispatcher.dispatch(TAKE_LAMP);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEqualTo("the Response");
    }

    @Test
    void nobodyAnswers() {
        ExecutionResult result = dispatcher.dispatch(TAKE_LAMP);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
    }

    @Test
    void forACharacter_itsOrdersAnswer_notTheResponses() {
        workflow.addResponse(TAKE_LAMP, saying(TAKE_LAMP, "the Response"));
        Item robot = new Item(new DescriptionProvider("robot"), true);
        gameContext.setActor(robot);

        assertThat(dispatcher.dispatch(TAKE_LAMP).getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());

        robot.getOrders().addCommand(saying(TAKE_LAMP, "the robot"));

        assertThat(dispatcher.dispatch(TAKE_LAMP).getResultMessage()).isEqualTo("the robot");
    }

    @Test
    void withItem_keepsEverythingButAdjectiveAndNoun() {
        GenericCommandDescription putAll =
                new GenericCommandDescription("put", "old", "all", "in", "quickly", "big", "bag");
        putAll.setQuoted(List.of(TAKE_LAMP));

        TypedWords.of(putAll).withItem(new Item(new DescriptionProvider("brass", "lamp"), true)).putInto(gameContext);

        assertThat(TypedWords.of(gameContext))
                .isEqualTo(new TypedWords("put", "brass", "lamp", "in", "quickly", "big", "bag", List.of(TAKE_LAMP)));
        GenericCommandDescription words = TypedWords.of(gameContext).toDescription();
        assertThat(words).isEqualTo(new GenericCommandDescription("put", "brass", "lamp"));
        assertThat(words.getNoun2()).isEqualTo("bag");
        assertThat(words.getQuoted()).containsExactly(TAKE_LAMP);
    }

    private static GenericCommand saying(GenericCommandDescription someWords, String aText) {
        return new GenericCommand(someWords, new MessageAction(aText));
    }
}
