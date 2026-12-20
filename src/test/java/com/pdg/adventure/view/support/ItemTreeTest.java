package com.pdg.adventure.view.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** What items hold counts as much as what lies around. */
class ItemTreeTest {

    private ItemContainerData cat;
    private ItemData coin;
    private LocationData hall;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        VocabularyData vocabulary = new VocabularyData();
        cat = new ItemContainerData("cat");
        TestSupporter.createItem("cat", "cat", vocabulary).copyAttributesTo(cat);
        coin = TestSupporter.createItem("coin", "coin", vocabulary);
        cat.getItems().add(coin);
        cat.getItems().add(null); // a @DBRef that fails to resolve
        hall = TestSupporter.createLocation("hall", cat);
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
    }

    @Test
    void under_listsAHolderBeforeWhatItHolds() {
        assertThat(ItemTree.under(hall.getItemContainerData())).extracting(ItemTree.Placed::item)
                                                               .containsExactly(cat, coin);
    }

    @Test
    void find_tellsWhereAHeldThingIs() {
        assertThat(ItemTree.find(hall.getItemContainerData(), "coin")).get()
                                                                      .extracting(ItemTree.Placed::parent)
                                                                      .isSameAs(cat);
        assertThat(ItemTree.find(hall.getItemContainerData(), "nothing")).isEmpty();
    }

    @Test
    void all_includesThePocket() {
        ItemData key = new ItemData();
        adventure.getPlayerPocket().getItems().add(key);

        assertThat(ItemTree.all(adventure)).extracting(ItemTree.Placed::item).containsExactly(cat, coin, key);
    }

    @Test
    void theEditorsOfferHeldThingsAndHolders() {
        assertThat(AdventureContents.collectAllItems(adventure)).contains(cat, coin);
        assertThat(AdventureContents.collectAllContainers(adventure)).contains(cat);
    }

    @Test
    void aHolderAsContainer_isNamedByItsContents() {
        assertThat(AdventureContents.containerLabel(adventure, cat)).isEqualTo("Contents of a cat");
        assertThat(AdventureContents.containerLabel(adventure, adventure.getPlayerPocket())).isEqualTo("your pocket");
    }

    @Test
    void all_endsWithTheItemsThatAreNotPlaced() {
        ItemData key = new ItemData();
        adventure.getPlayerPocket().getItems().add(key);
        ItemContainerData chest = new ItemContainerData("chest");
        ItemData ring = new ItemData();
        chest.getItems().add(ring);
        TestSupporter.addUnplaced(adventure, chest);

        assertThat(ItemTree.all(adventure)).extracting(ItemTree.Placed::item)
                                           .containsExactly(cat, coin, key, chest, ring);
    }
}
