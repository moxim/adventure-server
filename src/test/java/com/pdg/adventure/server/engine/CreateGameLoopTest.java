package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.CreateAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** {@code ring bell} conjures up a ghost, which is nowhere before that and cannot be picked up. */
class CreateGameLoopTest {

    private final StringBuilder told = new StringBuilder();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;
    private GenericContainer pocket;
    private GenericContainer roomItems;
    private Item ghost;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(line -> told.append(line).append('\n'));
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        gameContext.setPocket(pocket);
        roomItems = new GenericContainer(new DescriptionProvider("room"), 10);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("throne", "room"), roomItems));

        ghost = new Item(new DescriptionProvider("pale", "ghost"), false);
        ghost.addCommand(new GenericCommand(new GenericCommandDescription("greet", "", "ghost"),
                                            new MessageAction("Boo!")));
        Map<String, Item> allItems = new HashMap<>(Map.of(ghost.getId(), ghost));

        Vocabulary vocabulary = new Vocabulary();
        for (String verb : List.of("ring", "take", "greet")) {
            vocabulary.createNewWord(verb, Word.Type.VERB);
        }
        for (String noun : List.of("bell", "ghost")) {
            vocabulary.createNewWord(noun, Word.Type.NOUN);
        }

        workflow = gameContext.setUpWorkflows();
        GenericCommandDescription take = new GenericCommandDescription("take", "", VocabularyData.WILDCARD_NOUN);
        workflow.addResponse(take, new GenericCommand(take, new AutoTakeAction(gameContext, allItems)));
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, new VariableProvider());
    }

    @Test
    void create_bringsItIntoTheRoom() {
        ringingTheBellCreatesTheGhostIn(roomItems);

        type("ring bell");

        assertThat(roomItems.getContents()).containsExactly(ghost);
        assertThat(told.toString()).contains("ghost appears in the room.");
    }

    @Test
    void itsOwnCommandsRunAfterwards() {
        ringingTheBellCreatesTheGhostIn(roomItems);

        type("greet ghost");
        assertThat(told.toString()).doesNotContain("Boo!");

        type("ring bell");
        type("greet ghost");
        assertThat(told.toString()).contains("Boo!");
    }

    @Test
    void itStillCannotBeTaken() {
        ringingTheBellCreatesTheGhostIn(roomItems);
        type("ring bell");

        type("take ghost");

        assertThat(told.toString()).contains(SystemMessageKey.SM8.defaultText());
        assertThat(pocket.getContents()).isEmpty();
        assertThat(roomItems.getContents()).containsExactly(ghost);
    }

    @Test
    void create_intoThePocketAndIntoAChest_works() {
        ringingTheBellCreatesTheGhostIn(pocket);
        type("ring bell");
        assertThat(pocket.getContents()).containsExactly(ghost);

        GenericContainer chest = new GenericContainer(new DescriptionProvider("chest"), 10, true);
        new CreateAction(ghost, () -> chest, gameContext).execute();

        assertThat(chest.getContents()).containsExactly(ghost);
        assertThat(pocket.getContents()).isEmpty();
    }

    private void ringingTheBellCreatesTheGhostIn(Container aPlace) {
        GenericCommandDescription ring = new GenericCommandDescription("ring", "", "bell");
        workflow.addResponse(ring, new GenericCommand(ring, new CreateAction(ghost, () -> aPlace, gameContext)));
    }

    private void type(String aLine) {
        gameLoop.processCommand(aLine);
    }
}
