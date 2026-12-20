package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.action.DestroyAction;
import com.pdg.adventure.server.action.LightAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.condition.WornCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestMappings;
import com.pdg.adventure.support.TestRuns;

/** Destroy, Light and the Carried, Here and Worn conditions can work on the item the player typed ("~"). */
class TypedItemTest {

    private final Map<String, Item> allItems = new HashMap<>();

    private GameContext gameContext;
    private GenericContainer pocket;
    private GenericContainer hallItems;
    private DestroyAction destroy;
    private LightAction light;
    private CarriedCondition carried;
    private HereCondition here;
    private WornCondition worn;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        hallItems = new GenericContainer(new DescriptionProvider("hall items"), 10);
        gameContext.setPocket(pocket);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("great", "hall"), hallItems));
        RunContext run = TestRuns.with(new World(new HashMap<>(), allItems, new HashMap<>()), gameContext);

        DestroyActionData destroyData = new DestroyActionData();
        destroyData.setTypedItem(true);
        destroy = TestMappings.map(destroyData, run);
        LightActionData lightData = new LightActionData();
        lightData.setTypedItem(true);
        lightData.setLumen(40);
        light = TestMappings.map(lightData, run);
        CarriedConditionData carriedData = new CarriedConditionData();
        carriedData.setTypedItem(true);
        carried = TestMappings.map(carriedData, run);
        HereConditionData hereData = new HereConditionData();
        hereData.setTypedItem(true);
        here = TestMappings.map(hereData, run);
        WornConditionData wornData = new WornConditionData();
        wornData.setTypedItem(true);
        worn = TestMappings.map(wornData, run);
    }

    // ---- Destroy

    @Test
    void destroy_removesTheCarriedItemThePlayerNamed() {
        Item coin = item("gold", "coin", pocket);
        item("iron", "key", pocket);
        type("eat", "", "coin");

        ExecutionResult result = destroy.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(pocket.getContents()).doesNotContain(coin).hasSize(1);
    }

    @Test
    void destroy_removesAnItemLyingHereWhenNoneIsCarried() {
        Item coin = item("gold", "coin", hallItems);
        type("eat", "", "coin");

        destroy.execute();

        assertThat(hallItems.getContents()).doesNotContain(coin);
    }

    @Test
    void destroy_severalKindsOfItem_askWhichAndDestroyNothing() {
        item("gold", "coin", pocket);
        item("silver", "coin", pocket);
        type("eat", "", "coin");

        ExecutionResult result = destroy.execute();

        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM61.defaultText().formatted("coin", "eat"));
        assertThat(pocket.getContents()).hasSize(2);
    }

    @Test
    void destroy_anItemThatIsNotHere_isRefusedAndNothingIsDestroyed() {
        Item faraway = item("gold", "coin", new GenericContainer(new DescriptionProvider("elsewhere"), 10));
        type("eat", "", "coin");

        ExecutionResult result = destroy.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM28.defaultText());
        assertThat(faraway.getParentContainer()).isNotNull();
    }

    // ---- Light

    @Test
    void light_setsTheLightOfTheItemThePlayerNamed() {
        Item lamp = item("brass", "lamp", pocket);
        type("light", "", "lamp");

        ExecutionResult result = light.execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(lamp.getLight()).isEqualTo(40);
    }

    @Test
    void light_aNounThatIsNoItem_isNotUnderstood() {
        type("light", "", "kiss");

        assertThat(light.execute().getResultMessage()).isEqualTo(SystemMessageKey.SM8.defaultText());
    }

    // ---- Carried

    @Test
    void carried_holdsWhenTheNamedItemIsInThePocket() {
        item("gold", "coin", pocket);
        type("give", "", "coin");

        assertThat(carried.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void carried_failsForAnItemOnlyLyingHere() {
        item("gold", "coin", hallItems);
        type("give", "", "coin");

        ExecutionResult result = carried.check();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM28.defaultText());
    }

    @Test
    void carried_theTypedAdjectiveMustMatchWhenSomeCarriedItemHasIt() {
        item("gold", "coin", pocket);
        type("give", "silver", "coin");

        assertThat(carried.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        item("silver", "coin", pocket);
        assertThat(carried.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void carried_withoutANoun_fails() {
        item("gold", "coin", pocket);
        type("give", "", "");

        assertThat(carried.check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    }

    @Test
    void carried_asksAboutTheActorsThingsWhenACharacterActs() {
        GenericContainer cat = new GenericContainer(new DescriptionProvider("black", "cat"), 10, true);
        hallItems.add(cat);
        item("gold", "coin", pocket);
        gameContext.setActor(cat);
        type("give", "", "coin");

        assertThat(carried.check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    }

    // ---- Here

    @Test
    void here_holdsWhenTheNamedItemLiesHere() {
        item("gold", "coin", hallItems);
        type("take", "", "coin");

        assertThat(here.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void here_failsForAnItemOnlyCarried() {
        item("gold", "coin", pocket);
        type("take", "", "coin");

        ExecutionResult result = here.check();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM26.defaultText().formatted("coin"));
    }

    // ---- Worn

    @Test
    void worn_holdsWhenTheNamedCarriedItemIsWorn() {
        Item coat = item("warm", "coat", pocket);
        coat.setIsWorn(true);
        type("remove", "", "coat");

        assertThat(worn.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void worn_failsWhenTheNamedItemIsCarriedButNotWorn() {
        item("warm", "coat", pocket);
        type("remove", "", "coat");

        ExecutionResult result = worn.check();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM50.defaultText().formatted("coat"));
    }

    // ---- the fixed forms are unchanged

    @Test
    void worn_namingItsItem_needsItToBeCarried() {
        Item coat = item("warm", "coat", hallItems);
        coat.setIsWorn(true);
        WornCondition coatIsWorn = new WornCondition(coat, gameContext);

        assertThat(coatIsWorn.check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);

        hallItems.remove(coat);
        pocket.add(coat);
        assertThat(coatIsWorn.check().getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void worn_namingItsItem_seesWhatThePlayerWears_whileACharacterActs() {
        Item coat = item("warm", "coat", pocket);
        coat.setIsWorn(true);
        gameContext.setActor(new GenericContainer(new DescriptionProvider("cat"), 5));

        assertThat(new WornCondition(coat, gameContext).check().getExecutionState())
                .isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void theFixedForms_stillNameTheirOwnItem() {
        Item coin = item("gold", "coin", pocket);
        Item coat = item("warm", "coat", pocket);
        type("x", "", "nothing");

        assertThat(new CarriedCondition(coin, gameContext).check().getExecutionState())
                .isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(new WornCondition(coat, gameContext).check().getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        new LightAction(coin, 10).execute();
        assertThat(coin.getLight()).isEqualTo(10);
        new DestroyAction(coin, gameContext).execute();
        assertThat(pocket.getContents()).doesNotContain(coin);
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
