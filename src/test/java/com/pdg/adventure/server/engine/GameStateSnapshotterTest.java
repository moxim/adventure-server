package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.GameSnapshotData;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.PictureMode;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

class GameStateSnapshotterTest {

    private GameContext gameContext;
    private VariableProvider variables;
    private GameStateSnapshotter snapshotter;
    private RunContext run;

    private GenericContainer pocket;
    private GenericContainer hallItems;
    private GenericContainer cellarItems;
    private Location hall;
    private Location cellar;
    private Item apple;
    private Item lamp;
    private Item cloak;
    private Item sword;
    private Item ring;

    private Map<String, Item> items;
    private Map<String, Container> containers;

    private GenericContainer addHolderToTheHall(String aNoun) {
        GenericContainer holder = new GenericContainer(new DescriptionProvider(aNoun), 10, true);
        hallItems.add(holder);
        items.put(holder.getId(), holder);
        containers.put(holder.getId(), holder);
        return holder;
    }

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        hallItems = new GenericContainer(new DescriptionProvider("hall items"), 10);
        cellarItems = new GenericContainer(new DescriptionProvider("cellar items"), 10);
        gameContext.setPocket(pocket);
        hall = new Location(new DescriptionProvider("great", "hall"), hallItems);
        cellar = new Location(new DescriptionProvider("dark", "cellar"), cellarItems);
        gameContext.setCurrentLocation(hall);

        apple = new Item(new DescriptionProvider("red", "apple"), true);
        lamp = new Item(new DescriptionProvider("brass", "lamp"), true);
        cloak = new Item(new DescriptionProvider("grey", "cloak"), true);
        sword = new Item(new DescriptionProvider("rusty", "sword"), true);
        ring = new Item(new DescriptionProvider("gold", "ring"), true);
        hallItems.add(apple);
        hallItems.add(lamp);
        lamp.setLight(50);
        pocket.add(cloak);
        cloak.setIsWorn(true);
        cellarItems.add(sword);
        // the ring is known to the game but lies in no container yet ("nowhere")

        items = new HashMap<>();
        for (Item item : List.of(apple, lamp, cloak, sword, ring)) {
            items.put(item.getId(), item);
        }
        containers = new HashMap<>();
        for (GenericContainer container : List.of(pocket, hallItems, cellarItems)) {
            containers.put(container.getId(), container);
        }
        Map<String, Location> locations = new HashMap<>();
        locations.put(hall.getId(), hall);
        locations.put(cellar.getId(), cellar);
        variables = new VariableProvider();
        variables.set("score", 7);

        run = TestRuns.with(new World(locations, items, containers), gameContext, variables);
        snapshotter = new GameStateSnapshotter();
    }

    @Test
    void capture_recordsLocationPictureKnownItemsAndOrderedContainers() {
        hall.setTimesVisited(3);
        gameContext.setCurrentPictureId("pic-1");
        gameContext.setPictureMode(PictureMode.ON);

        GameSnapshotData snapshot = snapshotter.capture(run);

        assertThat(snapshot.getCurrentLocationId()).isEqualTo(hall.getId());
        assertThat(snapshot.getCurrentPictureId()).isEqualTo("pic-1");
        assertThat(snapshot.getPictureMode()).isEqualTo(PictureMode.ON);
        assertThat(snapshot.getKnownItemIds())
                .containsExactlyInAnyOrder(apple.getId(), lamp.getId(), cloak.getId(), sword.getId(), ring.getId());
        assertThat(snapshot.getContainers().get(hallItems.getId())).containsExactly(apple.getId(), lamp.getId());
        assertThat(snapshot.getContainers().get(pocket.getId())).containsExactly(cloak.getId());
        assertThat(snapshot.getWornItemIds()).containsExactly(cloak.getId());
        assertThat(snapshot.getLumen()).containsOnly(Map.entry(lamp.getId(), 50));
        assertThat(snapshot.getVisits()).containsEntry(hall.getId(), 3);
        assertThat(snapshot.getVariables()).containsEntry("score", 7);
    }

    @Test
    void restore_putsAThingBackIntoTheItemThatHeldIt() {
        GenericContainer cat = addHolderToTheHall("cat");
        hallItems.remove(apple);
        cat.add(apple);
        GameSnapshotData snapshot = snapshotter.capture(run);
        cat.remove(apple);
        hallItems.add(apple);

        snapshotter.restore(run, snapshot);

        assertThat(cat.getContents()).containsExactly(apple);
        assertThat(apple.getParentContainer()).isSameAs(cat);
        assertThat(hallItems.contains(apple)).isFalse();
    }

    @Test
    void restore_leavesAHolderTheSnapshotDoesNotKnowAsAuthored() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        GenericContainer cat = addHolderToTheHall("cat");
        Item coin = new Item(new DescriptionProvider("coin"), true);
        items.put(coin.getId(), coin);
        cat.add(coin);

        snapshotter.restore(run, snapshot);

        assertThat(cat.getContents()).containsExactly(coin);
    }

    @Test
    void capture_recordsWhatThePlayerCanCarry() {
        pocket.setMaxSize(4);
        pocket.setMaxWeight(25);

        GameSnapshotData snapshot = snapshotter.capture(run);

        assertThat(snapshot.getPocketMaxSize()).isEqualTo(4);
        assertThat(snapshot.getPocketMaxWeight()).isEqualTo(25);
    }

    @Test
    void restore_putsBackWhatThePlayerCanCarry() {
        pocket.setMaxSize(4);
        pocket.setMaxWeight(25);
        GameSnapshotData snapshot = snapshotter.capture(run);
        pocket.setMaxSize(10);
        pocket.setMaxWeight(Integer.MAX_VALUE);

        assertThat(snapshotter.restore(run, snapshot)).isTrue();

        assertThat(pocket.getMaxSize()).isEqualTo(4);
        assertThat(pocket.getMaxWeight()).isEqualTo(25);
    }

    @Test
    void restore_bringsBackTheSavedTimeout() {
        variables.set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 5);
        variables.set(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, 1);
        GameSnapshotData snapshot = snapshotter.capture(run);
        variables.set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 0);
        variables.set(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, 0);

        assertThat(snapshotter.restore(run, snapshot)).isTrue();

        assertThat(variables.getAllAsMap()).containsEntry(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 5)
                                           .containsEntry(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, 1);
    }

    @Test
    void restore_ofASaveWithoutTimeoutVariables_leavesThemAlone() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.getVariables().remove(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME);
        variables.set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 9);

        assertThat(snapshotter.restore(run, snapshot)).isTrue();

        assertThat(variables.getAllAsMap()).containsEntry(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 9);
    }

    @Test
    void restore_ofASaveFromBeforeTheAbilityExisted_leavesTheLimitsAlone() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.setPocketMaxSize(null);
        snapshot.setPocketMaxWeight(null);
        pocket.setMaxSize(7);
        pocket.setMaxWeight(30);

        assertThat(snapshotter.restore(run, snapshot)).isTrue();

        assertThat(pocket.getMaxSize()).isEqualTo(7);
        assertThat(pocket.getMaxWeight()).isEqualTo(30);
    }

    @Test
    void capture_countsAnItemInNoContainerAsKnownButUnplaced() {
        GameSnapshotData snapshot = snapshotter.capture(run);

        assertThat(snapshot.getKnownItemIds()).contains(ring.getId());
        assertThat(snapshot.getContainers().values()).noneMatch(ids -> ids.contains(ring.getId()));
    }

    @Test
    void restore_putsEverythingBackAsCaptured() {
        hall.setTimesVisited(3);
        gameContext.setPictureMode(PictureMode.OFF);
        GameSnapshotData snapshot = snapshotter.capture(run);
        gameContext.setPictureMode(PictureMode.ON);

        // play on: take the apple, drop the cloak into the cellar and take it off, move, change the world
        hallItems.remove(apple);
        pocket.add(apple);
        pocket.remove(cloak);
        cloak.setIsWorn(false);
        cellarItems.add(cloak);
        lamp.setLight(0);
        hall.setTimesVisited(9);
        variables.set("score", 99);
        gameContext.setCurrentLocation(cellar);
        gameContext.setCurrentPictureId("other");

        boolean restored = snapshotter.restore(run, snapshot);

        assertThat(restored).isTrue();
        assertThat(hallItems.getContents()).containsExactly(apple, lamp);
        assertThat(pocket.getContents()).containsExactly(cloak);
        assertThat(cellarItems.getContents()).containsExactly(sword);
        assertThat(apple.getParentContainer()).isSameAs(hallItems);
        assertThat(cloak.getParentContainer()).isSameAs(pocket);
        assertThat(cloak.isWorn()).isTrue();
        assertThat(lamp.getLight()).isEqualTo(50);
        assertThat(hall.getTimesVisited()).isEqualTo(3);
        assertThat(variables.get("score").orElseThrow().value()).isEqualTo(7);
        assertThat(gameContext.getCurrentLocation()).isSameAs(hall);
        assertThat(gameContext.getCurrentPictureId()).isNull();
        assertThat(gameContext.getPictureMode()).isEqualTo(PictureMode.OFF);
    }

    @Test
    void restore_showsNoOverlays_whateverWasOnTheSamePictureBefore() {
        gameContext.setCurrentPictureId("room");
        GameSnapshotData snapshot = snapshotter.capture(run);
        gameContext.showOverlay(1, 1, 1, 1, "x");

        snapshotter.restore(run, snapshot);

        assertThat(gameContext.getCurrentPictureId()).isEqualTo("room");
        assertThat(gameContext.getOverlays()).isEmpty();
    }

    @Test
    void restore_putsTheClickModeBack() {
        gameContext.setClickMode(ClickMode.ON);
        GameSnapshotData snapshot = snapshotter.capture(run);
        gameContext.setClickMode(ClickMode.OFF);

        snapshotter.restore(run, snapshot);

        assertThat(snapshot.getClickMode()).isEqualTo(ClickMode.ON);
        assertThat(gameContext.getClickMode()).isEqualTo(ClickMode.ON);
    }

    @Test
    void restore_ofASaveWithoutAClickMode_switchesClicksOff() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.setClickMode(null);
        gameContext.setClickMode(ClickMode.ON);

        snapshotter.restore(run, snapshot);

        assertThat(gameContext.getClickMode()).isEqualTo(ClickMode.OFF);
    }

    @Test
    void restore_ofASaveWithoutAPictureMode_goesBackToTheDefaultMode() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.setPictureMode(null);
        gameContext.setPictureMode(PictureMode.ON);

        snapshotter.restore(run, snapshot);

        assertThat(gameContext.getPictureMode()).isEqualTo(PictureMode.DEFAULT);
    }

    @Test
    void restore_bringsBackAnItemDestroyedAfterTheSave() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        // what DestroyAction does: remove from the container, leave getParentContainer() stale
        apple.getParentContainer().remove(apple);

        snapshotter.restore(run, snapshot);

        assertThat(hallItems.getContents()).containsExactly(apple, lamp);
    }

    @Test
    void restore_removesAnItemThatWasNowhereAtSaveTime() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        hallItems.add(ring);

        snapshotter.restore(run, snapshot);

        assertThat(hallItems.getContents()).containsExactly(apple, lamp);
        assertThat(hallItems.getContents()).doesNotContain(ring);
    }

    @Test
    void restore_ofASaveFromAfterItWasCreated_putsItWhereItWas() {
        hallItems.add(ring);
        GameSnapshotData snapshot = snapshotter.capture(run);
        hallItems.remove(ring); // a fresh game: the ring is nowhere until it is created again

        snapshotter.restore(run, snapshot);

        assertThat(hallItems.getContents()).containsExactly(apple, lamp, ring);
        assertThat(ring.getParentContainer()).isSameAs(hallItems);
    }

    @Test
    void restore_leavesItemsTheSaveNeverKnewAlone() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        Item newKey = new Item(new DescriptionProvider("silver", "key"), true);
        hallItems.add(newKey);

        snapshotter.restore(run, snapshot);

        assertThat(hallItems.getContents()).containsExactly(apple, lamp, newKey);
    }

    @Test
    void restore_withAMissingSavedLocation_changesNothing() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.setCurrentLocationId("gone");
        hallItems.remove(apple);
        pocket.add(apple);

        boolean restored = snapshotter.restore(run, snapshot);

        assertThat(restored).isFalse();
        assertThat(pocket.getContents()).contains(apple);
        assertThat(gameContext.getCurrentLocation()).isSameAs(hall);
    }

    @Test
    void restore_skipsIdsThatNoLongerExist_andRestoresTheRest() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.getContainers().put("vanished-container", List.of(apple.getId()));
        snapshot.getContainers().get(hallItems.getId()).add("vanished-item");
        hallItems.remove(apple);
        pocket.add(apple);

        boolean restored = snapshotter.restore(run, snapshot);

        assertThat(restored).isTrue();
        assertThat(hallItems.getContents()).containsExactly(apple, lamp);
    }

    private static final GameColour RED = new GameColour("#FF0000");
    private static final GameColour BLUE = new GameColour("#0000FF");

    @Test
    void restore_putsInkAndPaperBack() {
        gameContext.setInk(RED);
        gameContext.setPaper(BLUE);
        GameSnapshotData snapshot = snapshotter.capture(run);
        gameContext.setInk(BLUE);
        gameContext.setPaper(null);

        snapshotter.restore(run, snapshot);

        assertThat(gameContext.getInk()).isEqualTo(RED);
        assertThat(gameContext.getPaper()).isEqualTo(BLUE);
    }

    @Test
    void restore_ofAnOlderSave_usesTheDefaultColours() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        assertThat(snapshot.getInk()).isNull();
        assertThat(snapshot.getPaper()).isNull();
        gameContext.setInk(RED);
        gameContext.setPaper(BLUE);

        snapshotter.restore(run, snapshot);

        assertThat(gameContext.getInk()).isNull();
        assertThat(gameContext.getPaper()).isNull();
    }

    @Test
    void restore_withABrokenColour_usesDefault() {
        GameSnapshotData snapshot = snapshotter.capture(run);
        snapshot.setInk("red; background:url(x)");
        snapshot.setPaper("nonsense");
        gameContext.setInk(RED);
        gameContext.setPaper(BLUE);

        assertThat(snapshotter.restore(run, snapshot)).isTrue();

        assertThat(gameContext.getInk()).isNull();
        assertThat(gameContext.getPaper()).isNull();
    }
}
