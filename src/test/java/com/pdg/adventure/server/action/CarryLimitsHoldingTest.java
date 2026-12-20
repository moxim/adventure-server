package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** What a holder holds counts against the weight limit of whoever picks it up. */
class CarryLimitsHoldingTest {

    @Test
    void aLoadedCat_isTooHeavyForAPocketThatCouldCarryTheCatAlone() {
        GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        pocket.setMaxWeight(5);
        GenericContainer cat = new GenericContainer(new DescriptionProvider("cat"), 10, true);
        Item gold = new Item(new DescriptionProvider("gold"), true);
        gold.setWeight(5);
        cat.add(gold);

        assertThat(CarryLimits.refusalFor(pocket, cat))
                .contains(SystemMessageKey.SM43.defaultText().formatted("cat"));
    }

    @Test
    void fromACarriedBag_isNotWeighedAgain() {
        GenericContainer pocket = pocketForFive();
        Item coin = coinIn(bagIn(pocket));

        assertThat(CarryLimits.refusalFor(pocket, coin)).isEmpty();
    }

    @Test
    void fromABagInACarriedChest_isNotWeighedAgain() {
        GenericContainer pocket = pocketForFive();
        GenericContainer chest = new GenericContainer(new DescriptionProvider("chest"), 10, true);
        pocket.add(chest);
        Item coin = coinIn(bagIn(chest));

        assertThat(CarryLimits.refusalFor(pocket, coin)).isEmpty();
    }

    @Test
    void fromABagOnTheFloor_isWeighed() {
        GenericContainer pocket = pocketForFive();
        pocket.add(item("feather", 1));
        Item coin = coinIn(bagIn(new GenericContainer(new DescriptionProvider("floor"), 10)));

        assertThat(CarryLimits.refusalFor(pocket, coin)).contains(tooHeavy());
    }

    @Test
    void fromACarriedBag_theNumberStillCounts() {
        GenericContainer pocket = pocketForFive();
        Item coin = coinIn(bagIn(pocket));
        pocket.setMaxSize(1);

        assertThat(CarryLimits.refusalFor(pocket, coin)).contains(SystemMessageKey.SM27.defaultText());
    }

    @Test
    void fromADestroyedBag_isWeighed() {
        GenericContainer pocket = pocketForFive();
        GenericContainer bag = bagIn(pocket);
        Item coin = coinIn(bag);
        pocket.remove(bag);
        bag.setParentContainer(pocket); // as Destroy leaves it
        pocket.add(item("feather", 1));

        assertThat(CarryLimits.refusalFor(pocket, coin)).contains(tooHeavy());
    }

    private static String tooHeavy() {
        return SystemMessageKey.SM43.defaultText().formatted("coin");
    }

    private static GenericContainer pocketForFive() {
        GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        pocket.setMaxWeight(5);
        return pocket;
    }

    private static GenericContainer bagIn(GenericContainer aContainer) {
        GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        aContainer.add(bag);
        return bag;
    }

    private static Item coinIn(GenericContainer aContainer) {
        Item coin = item("coin", 5);
        aContainer.add(coin);
        return coin;
    }

    private static Item item(String aNoun, int aWeight) {
        Item item = new Item(new DescriptionProvider(aNoun), true);
        item.setWeight(aWeight);
        return item;
    }
}
