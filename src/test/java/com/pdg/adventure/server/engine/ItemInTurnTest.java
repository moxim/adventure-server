package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** A command run for one certain item: others of the same name have no part in it. */
class ItemInTurnTest {

    private static final GenericCommandDescription TAKE_COIN = new GenericCommandDescription("take", "gold", "coin");

    private final Map<String, Item> allItems = new HashMap<>();
    private GameContext gameContext;
    private Workflow workflow;
    private CommandDispatcher dispatcher;
    private GenericContainer pocket;
    private GenericContainer roomItems;
    private Location room;
    private Item first;
    private Item second;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        gameContext.setPocket(pocket);
        roomItems = new GenericContainer(new DescriptionProvider("room items"), 10);
        room = new Location(new DescriptionProvider("room"), roomItems);
        gameContext.setCurrentLocation(room);
        workflow = gameContext.setUpWorkflows();
        dispatcher = new CommandDispatcher(gameContext);
        first = item("gold", "coin");
        second = item("gold", "coin");
        TypedWords.of(TAKE_COIN).putInto(gameContext);
    }

    @Test
    void autoTake_takesTheItemInTurn() {
        autoTakeAnything();
        gameContext.setItemInTurn(second);

        dispatcher.dispatch(TAKE_COIN);

        assertThat(pocket.getContents()).containsExactly(second);
        assertThat(roomItems.getContents()).containsExactly(first);
    }

    @Test
    void typedConditions_lookAtTheItemInTurn() {
        roomItems.remove(first);
        pocket.add(first);
        gameContext.setItemInTurn(second);

        assertThat(CarriedCondition.typedItem(gameContext).check().getExecutionState())
                .isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(HereCondition.typedItem(gameContext).check().getExecutionState())
                .isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void anItemsOwnCommand_runsOnlyForTheItemInTurn() {
        first.addCommand(saying("the first"));
        second.addCommand(saying("the second"));

        gameContext.setItemInTurn(second);

        assertThat(dispatcher.dispatch(TAKE_COIN).getResultMessage()).isEqualTo("the second");
    }

    @Test
    void theCommandOfAnother_isNotBorrowed() {
        autoTakeAnything();
        first.addCommand(saying("the first"));

        gameContext.setItemInTurn(second);
        dispatcher.dispatch(TAKE_COIN);

        assertThat(pocket.getContents()).containsExactly(second);
    }

    @Test
    void aCommandOfTheLocation_stillCounts() {
        room.addCommand(saying("the place"));
        first.addCommand(saying("the first"));

        gameContext.setItemInTurn(second);

        assertThat(dispatcher.dispatch(TAKE_COIN).getResultMessage()).isEqualTo("the place");
    }

    @Test
    void withoutAnItemInTurn_nothingChanges() {
        autoTakeAnything();
        item("blue", "suit");
        item("grey", "suit");
        GenericCommandDescription takeSuit = new GenericCommandDescription("take", "suit");
        TypedWords.of(takeSuit).putInto(gameContext);

        assertThat(dispatcher.dispatch(takeSuit).getResultMessage())
                .isEqualTo(SystemMessageKey.SM61.defaultText().formatted("suit", "take"));
    }

    private void autoTakeAnything() {
        GenericCommandDescription takeAny = new GenericCommandDescription("take", VocabularyData.WILDCARD_NOUN);
        workflow.addResponse(takeAny, new GenericCommand(takeAny, new AutoTakeAction(gameContext, allItems)));
    }

    private Item item(String anAdjective, String aNoun) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        roomItems.add(item);
        allItems.put(item.getId(), item);
        return item;
    }

    private static GenericCommand saying(String aText) {
        return new GenericCommand(TAKE_COIN, new MessageAction(aText));
    }
}
