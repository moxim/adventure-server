package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.MoveItemAction;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.action.MoveItemActionMapper;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** "give ~": a Move Item action that moves the item the player typed, whichever it is. */
class MoveTypedItemTest {

    private final Map<String, Item> allItems = new HashMap<>();
    private final MapperSupporter mapperSupporter = mock(MapperSupporter.class);

    private GameContext gameContext;
    private GenericContainer pocket;
    private GenericContainer hallItems;
    private GenericContainer pirate;
    private MoveItemAction action;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        hallItems = new GenericContainer(new DescriptionProvider("hall items"), 10);
        gameContext.setPocket(pocket);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("great", "hall"), hallItems));
        pirate = new GenericContainer(new DescriptionProvider("old", "pirate"), 10, true);
        hallItems.add(pirate);
        when(mapperSupporter.requireMappedContainer(eq("pirate-contents"), any())).thenReturn(pirate);
        MoveItemActionData data = new MoveItemActionData(null, "pirate-contents");
        data.setTypedItem(true);
        action = new MoveItemActionMapper(mapperSupporter, gameContext, adventureConfig()).mapToBO(data);
    }

    @Test
    void movesTheCarriedItemThePlayerNamed() {
        Item coin = item("gold", "coin", pocket);
        type("give", "", "coin");

        ExecutionResult result = action.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(pirate.getContents()).containsExactly(coin);
        assertThat(pocket.getContents()).isEmpty();
    }

    @Test
    void theTypedAdjectiveChoosesBetweenCarriedItems() {
        item("gold", "coin", pocket);
        Item silver = item("silver", "coin", pocket);
        type("give", "silver", "coin");

        action.execute();

        assertThat(pirate.getContents()).containsExactly(silver);
    }

    @Test
    void theCarriedItemWinsOverOneLyingHere() {
        Item carried = item("gold", "coin", pocket);
        item("gold", "coin", hallItems);
        type("give", "", "coin");

        action.execute();

        assertThat(pirate.getContents()).containsExactly(carried);
    }

    @Test
    void severalKindsOfItem_askWhich() {
        item("gold", "coin", pocket);
        item("silver", "coin", pocket);
        type("give", "", "coin");

        ExecutionResult result = action.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM61.defaultText().formatted("coin", "give"));
        assertThat(pirate.getContents()).isEmpty();
    }

    @Test
    void anItemNobodyHasHere_failsAndMovesNothing() {
        item("gold", "coin", new GenericContainer(new DescriptionProvider("elsewhere"), 10));
        type("give", "", "coin");

        ExecutionResult result = action.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM28.defaultText());
    }

    @Test
    void aNounThatIsNoItem_isNotUnderstood() {
        type("give", "", "kiss");

        ExecutionResult result = action.execute();

        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
    }

    @Test
    void noNoun_failsWithoutMovingAnything() {
        item("gold", "coin", pocket);
        type("give", "", "");

        ExecutionResult result = action.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(pirate.getContents()).isEmpty();
    }

    @Test
    void aFullDestination_keepsTheItemWhereItWas() {
        GenericContainer fullPirate = new GenericContainer(new DescriptionProvider("pirate"), 0, true);
        when(mapperSupporter.requireMappedContainer(eq("full"), any())).thenReturn(fullPirate);
        MoveItemActionData data = new MoveItemActionData(null, "full");
        data.setTypedItem(true);
        Item coin = item("gold", "coin", pocket);
        type("give", "", "coin");

        ExecutionResult result = new MoveItemActionMapper(mapperSupporter, gameContext, adventureConfig())
                .mapToBO(data).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(pocket.getContents()).containsExactly(coin);
    }

    @Test
    void whenACharacterActs_itIsTheCharactersItemThatMoves() {
        GenericContainer cat = new GenericContainer(new DescriptionProvider("black", "cat"), 10, true);
        hallItems.add(cat);
        Item catsCoin = item("gold", "coin", cat);
        item("gold", "coin", pocket);
        gameContext.setActor(cat);
        type("give", "", "coin");

        action.execute();

        assertThat(pirate.getContents()).containsExactly(catsCoin);
        assertThat(pocket.getContents()).hasSize(1);
    }

    @Test
    void theChoiceSurvivesMappingBackAndForth() {
        MoveItemActionMapper mapper = new MoveItemActionMapper(mapperSupporter, gameContext, adventureConfig());
        when(mapperSupporter.requireMappedContainer(eq("pirate-contents"), any())).thenReturn(pirate);
        pirate.setId("pirate-contents");

        MoveItemActionData data = mapper.mapToDO(action);

        assertThat(data.isTypedItem()).isTrue();
        assertThat(data.getThingId()).isNull();
        assertThat(data.getDestinationId()).isEqualTo("pirate-contents");
    }

    private AdventureConfig adventureConfig() {
        AdventureConfig config = mock(AdventureConfig.class);
        when(config.allItems()).thenReturn(allItems);
        return config;
    }

    private void type(String aVerb, String anAdjective, String aNoun) {
        gameContext.setCurrentVerb(aVerb);
        gameContext.setCurrentAdjective(anAdjective);
        gameContext.setCurrentNoun(aNoun);
    }

    private Item item(String anAdjective, String aNoun, GenericContainer aPlace) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        aPlace.add(item);
        allItems.put(item.getId(), item);
        return item;
    }
}
