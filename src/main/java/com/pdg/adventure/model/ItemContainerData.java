package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;


/**
 * A container with the items in it: a location's, the player's pocket, or an item that holds things. It is stored
 * inside its adventure. Among the items of another container, its stored class name tells it from a plain item.
 */
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ItemContainerData extends ItemData {
    private List<ItemData> items = new ArrayList<>();

    private int maxSize;
    /** The most weight an item that holds things takes in; {@code null} means unlimited. */
    private Integer maxWeight;

    public ItemContainerData(String locationId) {
        maxSize = 10; // default max size
        getDescriptionData().setShortDescription("Items of %s".formatted(locationId));
    }

    @Override
    public String toString() {
        return "ItemContainerData{" +
               "id=" + getId() +
               ", itemCount=" + items.size() +
               "}";
    }
}
