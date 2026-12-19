package com.pdg.adventure.view.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;

/**
 * The items of an adventure with what they hold: an item that holds things is an {@link ItemContainerData} among the
 * items of the container it lies in.
 */
public final class ItemTree {

    private ItemTree() {
        // static helpers only
    }

    /** An item and the container whose list it is in. */
    public record Placed(ItemData item, ItemContainerData parent) {
    }

    /**
     * Everything in the container, however deeply held, a holder before what it holds. References that fail to
     * resolve are left out.
     */
    public static List<Placed> under(ItemContainerData aContainer) {
        List<Placed> found = new ArrayList<>();
        collect(aContainer, found);
        return found;
    }

    public static Optional<Placed> find(ItemContainerData aContainer, String anItemId) {
        return under(aContainer).stream().filter(placed -> placed.item().getId().equals(anItemId)).findFirst();
    }

    /** The item wherever it is in the adventure. */
    public static Optional<Placed> find(AdventureData anAdventure, String anItemId) {
        return all(anAdventure).stream().filter(placed -> placed.item().getId().equals(anItemId)).findFirst();
    }

    /** Every item of the adventure: those of each location, those the player starts with, then those not placed. */
    public static List<Placed> all(AdventureData anAdventure) {
        List<Placed> found = new ArrayList<>();
        for (LocationData location : anAdventure.getLocationData().values()) {
            collect(location.getItemContainerData(), found);
        }
        collect(anAdventure.getPlayerPocket(), found);
        collect(anAdventure.getUnplacedItems(), found);
        return found;
    }

    private static void collect(ItemContainerData aContainer, List<Placed> aFound) {
        if (aContainer == null || aContainer.getItems() == null) {
            return;
        }
        for (ItemData item : aContainer.getItems()) {
            if (item == null) {
                continue;
            }
            aFound.add(new Placed(item, aContainer));
            if (item instanceof ItemContainerData holder) {
                collect(holder, aFound);
            }
        }
    }
}
