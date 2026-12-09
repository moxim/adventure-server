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

import com.pdg.adventure.server.action.ExamineAction;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.AutoDropAction;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.action.DropActionMapper;
import com.pdg.adventure.server.mapper.action.InventoryActionMapper;
import com.pdg.adventure.server.mapper.action.TakeActionMapper;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

/** While a character is the actor, "carried", "the pocket" and "here" are the character's, not the player's. */
class ActorTest {

    private final Map<String, Item> allItems = new HashMap<>();
    private final MapperSupporter mapperSupporter = mock(MapperSupporter.class);

    private GameContext gameContext;
    private GenericContainer pocket;
    private GenericContainer hallItems;
    private GenericContainer cellarItems;
    private GenericContainer cat;
    private Item coin;
    private Item key;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        hallItems = new GenericContainer(new DescriptionProvider("hall items"), 10);
        cellarItems = new GenericContainer(new DescriptionProvider("cellar items"), 10);
        gameContext.setPocket(pocket);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("great", "hall"), hallItems));
        cat = new GenericContainer(new DescriptionProvider("black", "cat"), 10, true);
        hallItems.add(cat);
        coin = item("gold", "coin", hallItems);
        key = item("iron", "key", pocket);
        gameContext.setActor(cat);
    }

    @Test
    void withoutAnActor_thePlayerActs() {
        gameContext.setActor(null);

        assertThat(gameContext.getActorContainer()).isSameAs(pocket);
        assertThat(gameContext.getActorPlace()).isSameAs(hallItems);
    }

    @Test
    void autoTake_fillsTheCatNotThePocket() {
        autoTake("coin");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(pocket.getContents()).containsExactly(key);
    }

    @Test
    void aCatElsewhere_takesFromItsOwnRoom() {
        move(cat, hallItems, cellarItems);
        move(coin, hallItems, cellarItems);

        autoTake("coin");

        assertThat(cat.getContents()).containsExactly(coin);
    }

    @Test
    void aCarriedCat_actsInTheCurrentLocation() {
        move(cat, hallItems, pocket);

        autoTake("coin");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(pocket.getContents()).containsExactly(key, cat);
    }

    @Test
    void aCatInABagOnTheFloor_isStillInThatRoom() {
        GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        hallItems.add(bag);
        move(cat, hallItems, bag);

        assertThat(gameContext.getActorPlace()).isSameAs(hallItems);
    }

    @Test
    void drop_putsTheThingWhereTheCatIs() {
        move(cat, hallItems, cellarItems);
        move(coin, hallItems, cat);
        when(mapperSupporter.requireMappedItem(eq(coin.getId()), any())).thenReturn(coin);
        DropActionData data = new DropActionData();
        data.setThingId(coin.getId());

        new DropActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext).mapToBO(data).execute();

        assertThat(cellarItems.getContents()).contains(coin);
        assertThat(cat.getContents()).isEmpty();
    }

    @Test
    void autoDrop_dropsOnlyWhatTheCatHas() {
        move(coin, hallItems, cat);
        gameContext.setCurrentNoun("key");
        assertThat(new AutoDropAction(gameContext, allItems).execute().getExecutionState())
                .isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(pocket.getContents()).containsExactly(key);

        gameContext.setCurrentNoun("coin");
        new AutoDropAction(gameContext, allItems).execute();

        assertThat(hallItems.getContents()).contains(coin);
    }

    @Test
    void takeAndInventory_followTheCat() {
        when(mapperSupporter.requireMappedItem(eq(coin.getId()), any())).thenReturn(coin);
        TakeActionData data = new TakeActionData();
        data.setThingId(coin.getId());

        new TakeActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext).mapToBO(data).execute();
        String inventory = inventory().getResultMessage();

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(inventory).contains("coin").doesNotContain("key");
    }

    @Test
    void carriedAndHere_askAboutTheCat() {
        move(cat, hallItems, cellarItems);
        move(coin, hallItems, cat);
        Item lamp = item("brass", "lamp", cellarItems);

        assertThat(succeeds(new CarriedCondition(coin, gameContext).check())).isTrue();
        assertThat(succeeds(new CarriedCondition(key, gameContext).check())).isFalse();
        assertThat(succeeds(new HereCondition(lamp, gameContext).check())).isTrue();
    }

    @Test
    void anActorThatHoldsNothing_cannotTake() {
        Item rock = item("grey", "rock", hallItems);
        gameContext.setActor(rock);
        when(mapperSupporter.requireMappedItem(eq(coin.getId()), any())).thenReturn(coin);
        TakeActionData data = new TakeActionData();
        data.setThingId(coin.getId());

        assertThat(autoTake("coin").getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(new TakeActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext).mapToBO(data)
                                                                                                 .execute()
                                                                                                 .getResultMessage())
                .isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(inventory().getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(succeeds(new CarriedCondition(coin, gameContext).check())).isFalse();
        assertThat(hallItems.getContents()).contains(coin);
    }

    @Test
    void anActorThatIsNowhere_cannotDrop() {
        hallItems.remove(cat);
        cat.add(coin);
        gameContext.setCurrentNoun("coin");
        when(mapperSupporter.requireMappedItem(eq(coin.getId()), any())).thenReturn(coin);
        DropActionData data = new DropActionData();
        data.setThingId(coin.getId());

        assertThat(new AutoDropAction(gameContext, allItems).execute().getResultMessage())
                .isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(new DropActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext).mapToBO(data)
                                                                                                 .execute()
                                                                                                 .getResultMessage())
                .isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(succeeds(new HereCondition(key, gameContext).check())).isFalse();
    }

    @Test
    void aCat_refusesWhatExceedsItsMaximumWeight() {
        cat.setMaxWeight(3);
        coin.setWeight(5);

        ExecutionResult result = autoTake("coin");

        assertThat(result.getResultMessage())
                .isEqualTo(SystemMessageKey.SM43.defaultText().formatted(coin.getStrippedBasicDescription()));
        assertThat(hallItems.getContents()).contains(coin);
    }

    private Item item(String anAdjective, String aNoun, GenericContainer aPlace) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        aPlace.add(item);
        allItems.put(item.getId(), item);
        return item;
    }

    private static void move(Item aThing, GenericContainer aFrom, GenericContainer aTo) {
        aFrom.remove(aThing);
        aTo.add(aThing);
    }

    private ExecutionResult autoTake(String aNoun) {
        gameContext.setCurrentNoun(aNoun);
        return new AutoTakeAction(gameContext, allItems).execute();
    }

    private ExecutionResult inventory() {
        return new InventoryActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext)
                .mapToBO(new InventoryActionData()).execute();
    }

    private static boolean succeeds(ExecutionResult aResult) {
        return aResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }

    @Test
    void anActorThatHoldsNothing_cannotDropWhatThePlayerCarries() {
        gameContext.setActor(item("grey", "rock", hallItems));
        when(mapperSupporter.requireMappedItem(eq(key.getId()), any())).thenReturn(key);
        DropActionData data = new DropActionData();
        data.setThingId(key.getId());

        ExecutionResult result =
                new DropActionMapper(mapperSupporter, mock(AdventureConfig.class), gameContext).mapToBO(data).execute();

        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
        assertThat(pocket.getContents()).containsExactly(key);
    }

    @Test
    void anActorThatHoldsNothing_canStillLookAtThings() {
        gameContext.setActor(item("grey", "rock", hallItems));
        gameContext.setCurrentNoun("coin");

        assertThat(succeeds(new ExamineAction(gameContext).execute())).isTrue();
    }
}
