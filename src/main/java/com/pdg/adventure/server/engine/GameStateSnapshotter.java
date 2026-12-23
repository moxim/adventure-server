package com.pdg.adventure.server.engine;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.api.Containable;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.GameSnapshotData;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.Item;

/**
 * Captures the changing part of a running game and puts it back in place. The adventure itself (the authored
 * world) is never part of a snapshot. Works on the run it is given.
 */
@Component
public class GameStateSnapshotter {


    public GameSnapshotData capture(RunContext aRun) {
        GameContext gameContext = aRun.game();
        GameSnapshotData snapshot = new GameSnapshotData();
        Location current = gameContext.getCurrentLocation();
        snapshot.setCurrentLocationId(current == null ? null : current.getId());
        snapshot.setCurrentPictureId(gameContext.getCurrentPictureId());
        snapshot.setPictureMode(gameContext.getPictureMode());
        snapshot.setClickMode(gameContext.getClickMode());
        snapshot.setInk(hexOf(gameContext.getInk()));
        snapshot.setPaper(hexOf(gameContext.getPaper()));

        for (Item item : aRun.world().items().values()) {
            snapshot.getKnownItemIds().add(item.getId());
            if (item.isWorn()) {
                snapshot.getWornItemIds().add(item.getId());
            }
            if (item.getLight() != 0) {
                snapshot.getLumen().put(item.getId(), item.getLight());
            }
        }
        // Placement is read from the containers: DestroyAction leaves an item's parent pointer stale.
        for (Map.Entry<String, Container> entry : aRun.world().containers().entrySet()) {
            List<String> ids = snapshot.containerContents(entry.getKey());
            for (Containable containable : entry.getValue().getContents()) {
                if (containable instanceof Item item) {
                    ids.add(item.getId());
                }
            }
        }
        aRun.world().locations().forEach((id, location) -> snapshot.getVisits().put(id, location.getTimesVisited()));
        snapshot.getVariables().putAll(aRun.variables().getAllAsMap());
        Container pocket = gameContext.getPocket();
        if (pocket != null) {
            snapshot.setPocketMaxSize(pocket.getMaxSize());
            snapshot.setPocketMaxWeight(pocket.getMaxWeight());
        }
        return snapshot;
    }

    /**
     * Applies the snapshot to the current world, best-effort: ids that no longer exist are skipped and anything the
     * snapshot does not mention is left alone.
     *
     * @return false, with nothing changed, if the saved location no longer exists
     */
    public boolean restore(RunContext aRun, GameSnapshotData aSnapshot) {
        GameContext gameContext = aRun.game();
        Map<String, Location> locations = aRun.world().locations();
        Location savedLocation = locations.get(aSnapshot.getCurrentLocationId());
        if (savedLocation == null) {
            return false;
        }
        Map<String, Item> items = aRun.world().items();
        Map<String, Container> containers = aRun.world().containers();

        considerMovedItems(aSnapshot, items);

        considerContainerContents(aSnapshot, containers, items);

        considerItemStatesVisitsAndVariables(aSnapshot, items, locations, aRun.variables());

        considerPlayerAbility(gameContext, aSnapshot);

        gameContext.setCurrentLocation(savedLocation);
        gameContext.setCurrentPictureId(aSnapshot.getCurrentPictureId());
        gameContext.setPictureMode(aSnapshot.getPictureMode());
        gameContext.setClickMode(aSnapshot.getClickMode());
        gameContext.setInk(GameColour.parse(aSnapshot.getInk()).orElse(null));
        gameContext.setPaper(GameColour.parse(aSnapshot.getPaper()).orElse(null));
        gameContext.clearOverlays(); // not saved; also drops those of the same picture shown before the load
        return true;
    }

    private static String hexOf(GameColour aColour) {
        return aColour == null ? null : aColour.hex();
    }

    /** What the player can carry; a save from before it existed mentions none and leaves the adventure's own limits. */
    private static void considerPlayerAbility(final GameContext gameContext, final GameSnapshotData aSnapshot) {
        Container pocket = gameContext.getPocket();
        if (pocket == null) {
            return;
        }
        if (aSnapshot.getPocketMaxSize() != null) {
            pocket.setMaxSize(aSnapshot.getPocketMaxSize());
        }
        if (aSnapshot.getPocketMaxWeight() != null) {
            pocket.setMaxWeight(aSnapshot.getPocketMaxWeight());
        }
    }

    private static void considerMovedItems(final GameSnapshotData aSnapshot, final Map<String, Item> items) {
        for (String itemId : aSnapshot.getKnownItemIds()) {
            Item item = items.get(itemId);
            if (item != null && item.getParentContainer() != null) {
                item.getParentContainer().remove(item);
            }
        }
    }

    private static void considerContainerContents(final GameSnapshotData aSnapshot, final Map<String, Container> containers,
                                  final Map<String, Item> items) {
        aSnapshot.getContainers().forEach((containerId, itemIds) -> {
            Container container = containers.get(containerId);
            if (container == null) {
                return;
            }
            List<Containable> contents = new ArrayList<>();
            for (String itemId : itemIds) {
                Item item = items.get(itemId);
                if (item != null) {
                    contents.add(item);
                }
            }
            contents.addAll(container.getContents());
            container.setContents(contents);
            contents.forEach(containable -> containable.setParentContainer(container));
        });
    }

    private static void considerItemStatesVisitsAndVariables(final GameSnapshotData aSnapshot, final Map<String, Item> items,
                                                      final Map<String, Location> locations,
                                                      final VariableProvider aVariables) {
        for (String itemId : aSnapshot.getKnownItemIds()) {
            Item item = items.get(itemId);
            if (item != null) {
                item.setIsWorn(aSnapshot.getWornItemIds().contains(itemId));
                item.setLight(aSnapshot.getLumen().getOrDefault(itemId, 0));
            }
        }
        aSnapshot.getVisits().forEach((locationId, visits) -> {
            Location location = locations.get(locationId);
            if (location != null) {
                location.setTimesVisited(visits);
            }
        });
        aSnapshot.getVariables().forEach(aVariables::set);
    }
}
