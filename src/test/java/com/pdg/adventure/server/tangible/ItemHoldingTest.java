package com.pdg.adventure.server.tangible;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.action.CreateAction;
import com.pdg.adventure.server.action.ExamineAction;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.action.MoveItemAction;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;

/** An item that holds things is a container that is itself in a container. */
class ItemHoldingTest {

    private static Item item(String noun) {
        return new Item(new DescriptionProvider(noun), true);
    }

    private static GenericContainer holder(String noun) {
        return new GenericContainer(new DescriptionProvider(noun), 10, true);
    }

    private static GenericContainer storage(String noun) {
        return new GenericContainer(new DescriptionProvider(noun), 10);
    }

    @Test
    void aHolder_refusesItselfAndWhatItIsInside() {
        GenericContainer sack = holder("sack");
        GenericContainer bag = holder("bag");
        sack.add(bag);

        assertThat(bag.getParentContainer()).isSameAs(sack);
        assertThat(bag.add(bag).getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(bag.add(sack).getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(bag.getContents()).isEmpty();
    }

    @Test
    void aRefusedMove_leavesTheThingWhereItWas() {
        GenericContainer room = storage("room items");
        GenericContainer chest = storage("chest");
        Item statue = new Item(new DescriptionProvider("statue"), false);
        room.setContents(List.of(statue));
        statue.setParentContainer(room);

        ExecutionResult result = new MoveItemAction(statue, chest).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(SystemMessageKey.SM65.defaultText()
                                                                             .formatted("statue", "chest"));
        assertThat(room.contains(statue)).isTrue();
        assertThat(statue.getParentContainer()).isSameAs(room);
    }

    @Test
    void aMove_leavesTheThingOnlyAtTheDestination() {
        GenericContainer room = storage("room items");
        GenericContainer cat = holder("cat");
        Item coin = item("coin");
        room.add(coin);

        ExecutionResult result = new MoveItemAction(coin, cat).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(room.contains(coin)).isFalse();
        assertThat(cat.contains(coin)).isTrue();
        assertThat(coin.getParentContainer()).isSameAs(cat);
    }

    @Test
    void aMoveToWhereTheThingAlreadyIs_succeeds() {
        GenericContainer room = storage("room items");
        Item coin = item("coin");
        room.add(coin);

        ExecutionResult result = new MoveItemAction(coin, room).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(room.getContents()).containsExactly(coin);
        assertThat(coin.getParentContainer()).isSameAs(room);
    }

    @Test
    void aHoldersWeight_includesWhatItHolds() {
        GenericContainer cat = holder("cat");
        GenericContainer bag = holder("bag");
        Item gold = item("gold");
        gold.setWeight(5);
        bag.add(gold);
        cat.add(bag);

        assertThat(cat.getWeight()).isEqualTo(7);
    }

    @Test
    void aLampHeldByACarriedCat_lightsTheLocation() {
        Location cave = new Location(new DescriptionProvider("cave"), storage("cave items"));
        cave.setLight(0);
        GenericContainer pocket = storage("pocket");
        cave.setCarriedItems(pocket);
        GenericContainer cat = holder("cat");
        Item lamp = item("lamp");
        lamp.setLight(80);
        cat.add(lamp);
        pocket.add(cat);

        assertThat(cave.getPerceivedLight()).isEqualTo(80);
    }

    @Test
    void aHolder_offersOnlyItsOwnCommands() {
        GenericContainer cat = holder("cat");
        Item coin = item("coin");
        coin.setCommandProvider(providerFor("polish"));
        cat.setCommandProvider(providerFor("polish"));
        cat.add(coin);

        assertThat(cat.getMatchingCommandChain(new GenericCommandDescription("polish")))
                .containsExactlyElementsOf(cat.getCommandProvider().getAvailableCommands().values());
    }

    @Test
    void aStorageContainer_stillOffersTheCommandsOfWhatIsInIt() {
        GenericContainer room = storage("room items");
        Item coin = item("coin");
        coin.setCommandProvider(providerFor("polish"));
        room.add(coin);

        assertThat(room.getMatchingCommandChain(new GenericCommandDescription("polish")))
                .containsExactlyElementsOf(coin.getCommandProvider().getAvailableCommands().values());
    }

    private static GenericCommandProvider providerFor(String aVerb) {
        GenericCommandProvider provider = new GenericCommandProvider();
        provider.addCommand(new GenericCommand(new GenericCommandDescription(aVerb)));
        return provider;
    }

    @Test
    void creatingIntoAFullHolder_leavesTheThingWhereItWas() {
        GenericContainer room = new GenericContainer(new DescriptionProvider("room items"), 10);
        GenericContainer cat = new GenericContainer(new DescriptionProvider("cat"), 1, true);
        Item coin = new Item(new DescriptionProvider("coin"), true);
        Item bone = new Item(new DescriptionProvider("bone"), true);
        cat.add(coin);
        room.add(bone);

        ExecutionResult result = new CreateAction(bone, () -> cat, new GameContext()).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(room.getContents()).containsExactly(bone);
        assertThat(bone.getParentContainer()).isSameAs(room);
    }

    @Test
    void creatingSomethingIntoWhatIsInsideIt_leavesItWhereItWas() {
        GenericContainer room = new GenericContainer(new DescriptionProvider("room items"), 10);
        GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        GenericContainer cat = new GenericContainer(new DescriptionProvider("cat"), 10, true);
        room.add(bag);
        bag.add(cat);

        new CreateAction(bag, () -> cat, new GameContext()).execute();

        assertThat(room.getContents()).containsExactly(bag);
        assertThat(bag.getParentContainer()).isSameAs(room);
    }

    @Test
    void examiningAHolder_listsWhatItHolds() {
        GenericContainer room = storage("room items");
        GenericContainer bag = new GenericContainer(new DescriptionProvider("leather", "bag"), 10, true);
        bag.setLongDescription("An old bag.");
        Item coin = item("coin");
        Item key = item("key");
        bag.add(coin);
        bag.add(key);
        room.add(bag);
        GameContext gameContext = new GameContext();
        gameContext.setPocket(storage("pocket"));
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("hall"), room));
        gameContext.setCurrentNoun("bag");

        ExecutionResult result = new ExamineAction(gameContext).execute();

        assertThat(result.getResultMessage().lines()).containsExactly("An old bag.", "The leather bag holds:",
                coin.getEnrichedShortDescription() + ", ", key.getEnrichedShortDescription() + ".");
    }

    @Test
    void anEmptyHolder_saysThatItHoldsNothing() {
        GenericContainer bag = holder("bag");
        bag.setLongDescription("An old bag.");

        assertThat(bag.getLongDescription().lines()).containsExactly("An old bag.", "The bag holds:",
                                                                       SystemMessageKey.SM53.defaultText());
    }

    @Test
    void theShortDescriptionOfAHolder_doesNotListItsContents() {
        GenericContainer bag = holder("bag");
        String shortDescription = bag.getShortDescription();
        String enriched = bag.getEnrichedShortDescription();
        bag.add(item("coin"));

        assertThat(bag.getShortDescription()).isEqualTo(shortDescription);
        assertThat(bag.getEnrichedShortDescription()).isEqualTo(enriched);
    }

    @Test
    void aLitHolder_givesItsLightLevelBeforeItsContents() {
        GenericContainer cat = holder("cat");
        cat.setLight(40);
        cat.add(item("coin"));

        assertThat(cat.getLongDescription()).containsSubsequence("light level is at 40", "The cat holds:", "coin");
    }
}
