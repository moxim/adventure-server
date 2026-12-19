package com.pdg.adventure.view.item;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.ItemTree;

/** Where an item can start, and what moving it to another place changes. */
class ItemPlacementTest {

    private VocabularyData vocabulary;
    private AdventureData adventure;
    private LocationData hall;
    private LocationData cellar;
    private ItemData lamp;
    private ItemContainerData bag;
    private ItemData coin;
    private ItemData coat;
    private ItemData ghost;
    private ItemContainerData chest;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        hall = TestSupporter.createLocation("hall");
        cellar = TestSupporter.createLocation("cellar");
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall, cellar);
        lamp = put(item("lamp"), hall.getItemContainerData());
        bag = put(holder("bag"), hall.getItemContainerData());
        coin = put(item("coin"), bag);
        coat = put(item("coat"), adventure.getPlayerPocket());
        ghost = put(item("ghost"), adventure.getUnplacedItems());
        chest = put(holder("chest"), adventure.getUnplacedItems());
    }

    @Test
    void places_startWithNotPlaced_thenPocket_locations_holders() {
        assertThat(ItemPlacement.places(adventure)).extracting(ItemPlacement.Place::label)
                .containsExactly("Not placed", "your pocket", "cellar", "hall", "Contents of a bag (hall)",
                                 "Contents of a chest (Not placed)");
        assertThat(ItemPlacement.places(adventure)).extracting(ItemPlacement.Place::container)
                .containsExactly(adventure.getUnplacedItems(), adventure.getPlayerPocket(),
                                 cellar.getItemContainerData(), hall.getItemContainerData(), bag, chest);
    }

    @Test
    void places_withoutAPocket_leaveItOut() {
        adventure.setPlayerPocket(null);

        assertThat(ItemPlacement.places(adventure)).extracting(ItemPlacement.Place::label)
                .startsWith("Not placed", "cellar").doesNotContain("your pocket");
    }

    @Test
    void destinations_leaveOutWhereItIs_itself_andWhatItHolds() {
        put(holder("purse"), bag);

        assertThat(ItemPlacement.destinations(adventure, placed("bag"))).extracting(ItemPlacement.Place::label)
                .containsExactly("Not placed", "your pocket", "cellar", "Contents of a chest (Not placed)");
        assertThat(ItemPlacement.destinations(adventure, placed("ghost"))).extracting(ItemPlacement.Place::label)
                .doesNotContain("Not placed");
    }

    @Test
    void startsIn_ofAHeldItem_namesTheOutermostPlace() {
        ItemContainerData purse = put(holder("purse"), bag);

        assertThat(ItemPlacement.startsIn(adventure, adventure.getUnplacedItems())).isEqualTo("Not placed");
        assertThat(ItemPlacement.startsIn(adventure, adventure.getPlayerPocket())).isEqualTo("your pocket");
        assertThat(ItemPlacement.startsIn(adventure, hall.getItemContainerData())).isEqualTo("hall");
        assertThat(ItemPlacement.startsIn(adventure, bag)).isEqualTo("Contents of a bag (hall)");
        assertThat(ItemPlacement.startsIn(adventure, purse)).isEqualTo("Contents of a purse (hall)");
    }

    @Test
    void findContainer_findsEveryPlaceThatHoldsThings_butNotTheUnplacedList() {
        assertThat(ItemPlacement.findContainer(adventure, "chest")).containsSame(chest);
        assertThat(ItemPlacement.findContainer(adventure, adventure.getPlayerPocket().getId()))
                .containsSame(adventure.getPlayerPocket());
        assertThat(ItemPlacement.findContainer(adventure, hall.getItemContainerData().getId()))
                .containsSame(hall.getItemContainerData());
        assertThat(ItemPlacement.findContainer(adventure, adventure.getUnplacedItems().getId())).isEmpty();
        assertThat(ItemPlacement.findContainer(adventure, "lamp")).isEmpty();
        assertThat(ItemPlacement.findContainer(adventure, "nothing")).isEmpty();
        assertThat(ItemPlacement.findContainer(adventure, null)).isEmpty();
    }

    @Test
    void locationOf_looksAtAnyDepth() {
        ItemContainerData purse = put(holder("purse"), bag);

        assertThat(ItemPlacement.locationOf(adventure, hall.getItemContainerData())).containsSame(hall);
        assertThat(ItemPlacement.locationOf(adventure, purse)).containsSame(hall);
        assertThat(ItemPlacement.locationOf(adventure, chest)).isEmpty();
        assertThat(ItemPlacement.locationOf(adventure, adventure.getPlayerPocket())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "lamp, UNPLACED, -", "lamp, POCKET, -", "lamp, CELLAR, cellar", "lamp, BAG, hall", "lamp, CHEST, -",
            "coat, UNPLACED, -", "coat, CELLAR, cellar", "coat, BAG, hall",
            "ghost, POCKET, -", "ghost, CELLAR, cellar", "ghost, BAG, hall",
            "coin, UNPLACED, -", "coin, POCKET, -", "coin, HALL, hall", "coin, CHEST, -"})
    void move_betweenEveryKindOfPlace(String anItemId, String aDestination, String anExpectedLocationId) {
        ItemContainerData destination = container(aDestination);

        ItemPlacement.move(adventure, placed(anItemId), destination);

        assertThat(ItemTree.all(adventure)).filteredOn(placed -> placed.item().getId().equals(anItemId))
                .singleElement().satisfies(placed -> {
                    assertThat(placed.parent()).isSameAs(destination);
                    assertThat(placed.item().getParentContainerId()).isEqualTo(destination.getId());
                    assertThat(placed.item().getLocationId()).isEqualTo(anExpectedLocationId);
                });
        assertThat(ItemTree.all(adventure)).hasSize(6);
    }

    @Test
    void move_takesTheContentsAlong() {
        ItemPlacement.move(adventure, placed("bag"), cellar.getItemContainerData());

        assertThat(bag.getItems()).containsExactly(coin);
        assertThat(coin.getParentContainerId()).isEqualTo("bag");
        assertThat(coin.getLocationId()).isEqualTo("cellar");
    }

    @Test
    void move_outOfThePocket_takesItOff() {
        coat.setWorn(true);

        ItemPlacement.move(adventure, placed("coat"), hall.getItemContainerData());

        assertThat(coat.isWorn()).isFalse();
    }

    @Test
    void move_elsewhere_leavesWornAlone() {
        lamp.setWorn(true);

        ItemPlacement.move(adventure, placed("lamp"), cellar.getItemContainerData());

        assertThat(lamp.isWorn()).isTrue();
    }

    @Test
    void move_ignoresCanBePickedUp() {
        ghost.setContainable(false);

        assertThat(ItemPlacement.reasonAgainst(adventure, ghost, bag)).isEmpty();
        ItemPlacement.move(adventure, placed("ghost"), bag);

        assertThat(bag.getItems()).containsExactly(coin, ghost);
    }

    @Test
    void undo_putsEverythingBack() {
        ItemContainerData satchel = put(holder("satchel"), adventure.getPlayerPocket());
        ItemData pen = put(item("pen"), satchel);
        put(item("key"), adventure.getPlayerPocket());
        satchel.setWorn(true);

        Runnable undo = ItemPlacement.move(adventure, placed("satchel"), hall.getItemContainerData());
        assertThat(pen.getLocationId()).isEqualTo("hall");
        undo.run();

        assertThat(adventure.getPlayerPocket().getItems()).extracting(ItemData::getId)
                                                          .containsExactly("coat", "satchel", "key");
        assertThat(hall.getItemContainerData().getItems()).containsExactly(lamp, bag);
        assertThat(satchel.getParentContainerId()).isEqualTo(adventure.getPlayerPocket().getId());
        assertThat(satchel.getLocationId()).isNull();
        assertThat(satchel.isWorn()).isTrue();
        assertThat(pen.getParentContainerId()).isEqualTo("satchel");
        assertThat(pen.getLocationId()).isNull();
    }

    @Test
    void aMoveAndItsUndo_skipEntriesThatLeadNowhere() {
        hall.getItemContainerData().getItems().addFirst(null); // an earlier builder's reference without a document

        ItemPlacement.move(adventure, placed("lamp"), cellar.getItemContainerData()).run();

        assertThat(hall.getItemContainerData().getItems()).containsExactly(null, lamp, bag);
        assertThat(cellar.getItemContainerData().getItems()).isEmpty();
    }

    @Test
    void reasonAgainst_aFullContainer() {
        bag.setMaxSize(1);

        assertThat(ItemPlacement.reasonAgainst(adventure, lamp, bag))
                .contains("'a bag' already holds its maximum of 1 thing(s).");
    }

    @Test
    void reasonAgainst_aFullLocation() {
        hall.getItemContainerData().setMaxSize(1); // stored with every location, but it does not count
        assertThat(ItemPlacement.reasonAgainst(adventure, ghost, hall.getItemContainerData())).isEmpty();

        hall.setMaxItems(2);
        assertThat(ItemPlacement.reasonAgainst(adventure, ghost, hall.getItemContainerData()))
                .contains("'hall' already holds its maximum of 2 thing(s).");
    }

    @Test
    void reasonAgainst_aFullPocket() {
        adventure.getPlayerPocket().setMaxSize(1);

        assertThat(ItemPlacement.reasonAgainst(adventure, ghost, adventure.getPlayerPocket()))
                .contains("'your pocket' already holds its maximum of 1 thing(s).");
    }

    @Test
    void reasonAgainst_itselfOrItsContents() {
        ItemContainerData purse = put(holder("purse"), bag);

        assertThat(ItemPlacement.reasonAgainst(adventure, bag, bag))
                .contains("An item cannot be moved into itself or into something it holds.");
        assertThat(ItemPlacement.reasonAgainst(adventure, bag, purse))
                .contains("An item cannot be moved into itself or into something it holds.");
    }

    @Test
    void reasonAgainst_nestingTooDeep() {
        ItemContainerData deepest = cellar.getItemContainerData(); // the first level
        for (int level = 2; level <= ItemContainerData.MAX_DEPTH - 1; level++) {
            deepest = put(holder("box" + level), deepest);
        }

        assertThat(ItemPlacement.reasonAgainst(adventure, chest, deepest)).as("level 30").isEmpty();
        put(holder("casket"), chest);
        assertThat(ItemPlacement.reasonAgainst(adventure, chest, deepest)).as("the casket on level 31")
                .contains("Containers can be nested at most 30 deep.");
        assertThat(ItemPlacement.reasonAgainst(adventure, lamp, deepest)).as("a plain item").isEmpty();
    }

    @Test
    void reasonAgainst_theUnplacedList_isNeverFull() {
        for (int i = 0; i < 10; i++) {
            put(item("shade" + i), adventure.getUnplacedItems());
        }

        assertThat(ItemPlacement.reasonAgainst(adventure, lamp, adventure.getUnplacedItems())).isEmpty();
    }

    private ItemTree.Placed placed(String anItemId) {
        return ItemTree.all(adventure).stream().filter(placed -> placed.item().getId().equals(anItemId))
                       .findFirst().orElseThrow();
    }

    private ItemContainerData container(String aName) {
        return switch (aName) {
            case "UNPLACED" -> adventure.getUnplacedItems();
            case "POCKET" -> adventure.getPlayerPocket();
            case "HALL" -> hall.getItemContainerData();
            case "CELLAR" -> cellar.getItemContainerData();
            case "BAG" -> bag;
            default -> chest;
        };
    }

    private ItemData item(String aNoun) {
        return TestSupporter.createItem(aNoun, aNoun, vocabulary);
    }

    private ItemContainerData holder(String aNoun) {
        ItemContainerData holder = new ItemContainerData(aNoun);
        item(aNoun).copyAttributesTo(holder);
        return holder;
    }

    private <T extends ItemData> T put(T anItem, ItemContainerData aPlace) {
        aPlace.getItems().add(anItem);
        ItemPlacement.assignTo(adventure, anItem, aPlace);
        return anItem;
    }
}
