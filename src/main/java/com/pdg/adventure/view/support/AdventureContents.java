package com.pdg.adventure.view.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.view.item.ItemLocationPair;

/** What an adventure holds, gathered for lists and pickers: its items, containers and locations. */
public final class AdventureContents {

    private AdventureContents() {
    }

    /** The items of the locations, each with the location it is in, whether it lies there or something holds it. */
    public static List<ItemLocationPair> getItemLocationPairs(final Collection<LocationData> aLocationDataCollection) {
        List<ItemLocationPair> itemPairs = new ArrayList<>();
        for (LocationData location : aLocationDataCollection) {
            ItemTree.under(location.getItemContainerData())
                    .forEach(placed -> itemPairs.add(new ItemLocationPair(placed.item(), location)));
        }
        return itemPairs;
    }

    public static List<ItemData> collectAllItems(AdventureData adventureData) {
        return ItemTree.all(adventureData).stream().map(ItemTree.Placed::item).collect(Collectors.toList());
    }

    /** The pocket, the locations' containers and the items that hold things. */
    public static List<ItemContainerData> collectAllContainers(AdventureData adventureData) {
        List<ItemContainerData> allContainers = new ArrayList<>();
        if (adventureData.getPlayerPocket() != null) {
            allContainers.add(adventureData.getPlayerPocket());
        }
        for (LocationData location : adventureData.getLocationData().values()) {
            if (location.getItemContainerData() != null) {
                allContainers.add(location.getItemContainerData());
            }
        }
        for (ItemData item : collectAllItems(adventureData)) {
            if (item instanceof ItemContainerData holder) {
                allContainers.add(holder);
            }
        }
        return allContainers;
    }

    /** What the container pickers call a container: the pocket, a location, or what an item holds. */
    public static String containerLabel(AdventureData adventureData, ItemContainerData container) {
        if (container == null) {
            return "";
        }
        if (adventureData.getPlayerPocket() != null
            && container.getId().equals(adventureData.getPlayerPocket().getId())) {
            return "your pocket";
        }
        for (LocationData location : adventureData.getLocationData().values()) {
            if (location.getItemContainerData() != null
                && location.getItemContainerData().getId().equals(container.getId())) {
                return DescriptionTexts.formatDescription(location);
            }
        }
        return "Contents of " + DescriptionTexts.getDescriptionText(container.getDescriptionData()).trim();
    }

    public static List<LocationData> collectAllLocations(AdventureData adventureData) {
        return new ArrayList<>(adventureData.getLocationData().values());
    }
}
