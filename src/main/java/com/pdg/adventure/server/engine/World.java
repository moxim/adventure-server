package com.pdg.adventure.server.engine;

import java.util.HashMap;
import java.util.Map;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.basic.BasicData;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.tangible.Item;

/**
 * The locations, items and containers of one run, by id. Mapping an adventure fills it; mapped actions and
 * conditions resolve their references against it, so each run resolves against its own objects only.
 */
public final class World {

    private final Map<String, Location> locations;
    private final Map<String, Item> items;
    private final Map<String, Container> containers;

    public World() {
        this(new HashMap<>(), new HashMap<>(), new HashMap<>());
    }

    public World(Map<String, Location> aLocations, Map<String, Item> anItems, Map<String, Container> aContainers) {
        locations = aLocations;
        items = anItems;
        containers = aContainers;
    }

    public Map<String, Location> locations() {
        return locations;
    }

    public Map<String, Item> items() {
        return items;
    }

    public Map<String, Container> containers() {
        return containers;
    }

    public void add(Location aLocation) {
        locations.put(aLocation.getId(), aLocation);
    }

    public void add(Item anItem) {
        items.put(anItem.getId(), anItem);
    }

    public void add(Container aContainer) {
        containers.put(aContainer.getId(), aContainer);
    }

    public Location location(String anId) {
        return locations.get(anId);
    }

    public Item item(String anId) {
        return items.get(anId);
    }

    public Container container(String anId) {
        return containers.get(anId);
    }

    /**
     * Resolves an item reference that must exist. Mapped conditions and actions hold direct object references, so
     * an unresolved id here would surface much later as an NPE during command execution — fail at mapping time
     * instead, naming the broken reference.
     */
    public Item requireItem(String anId, BasicData aReferrer) {
        return require(items, anId, "item", aReferrer);
    }

    public Location requireLocation(String anId, BasicData aReferrer) {
        return require(locations, anId, "location", aReferrer);
    }

    public Container requireContainer(String anId, BasicData aReferrer) {
        return require(containers, anId, "container", aReferrer);
    }

    private static <T> T require(Map<String, T> aRegistry, String anId, String aKind, BasicData aReferrer) {
        T found = aRegistry.get(anId);
        if (found == null) {
            throw new IllegalStateException("Unknown %s id '%s' referenced by %s '%s'. Known %s ids: %s".formatted(
                    aKind, anId, aReferrer.getClass().getSimpleName(), aReferrer.getId(), aKind,
                    aRegistry.keySet()));
        }
        return found;
    }
}
