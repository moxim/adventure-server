package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Item data stored in MongoDB.
 * Items are stored in their own collection for better scalability and querying.
 */
@Document(collection = "items")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@CompoundIndex(name = "adventure_location_item_idx", def = "{'adventureId': 1, 'locationId': 1}")
public class ItemData extends ThingData {

    /**
     * The adventure this item belongs to.
     * Items are scoped per adventure.
     */
    private String adventureId;

    /**
     * The location this item is in.
     * Items are scoped per location within an adventure.
     */
    private String locationId;

    private boolean isContainable;
            // i.e. can be picked up and put into a container (like a pocket, location, chest, etc)
    private String parentContainerId; // The container this item is in (if any)
    private boolean isWearable;
    private boolean isWorn;
    private int lumen; // how much light this item emits, e.g. a lit torch; 0 = none, the default
    // How heavy this item is; 0 = weightless, the default is 1. The initializer also applies to
    // items stored before weight existed: Spring Data leaves a missing field untouched.
    private int weight = 1;

    // What the item does when told to (Speak runs these), apart from the commands the player can type. The initializer
    // also applies to items stored before orders existed: Spring Data leaves a missing field untouched.
    private CommandProviderData ordersData = new CommandProviderData();

//    private boolean isOpenable;
//    private boolean isOpen;
//    private boolean isLockable;
//    private boolean isLocked;
//    private String keyId;
//    private double volume;
//    private double capacity;
//    private boolean isTransparent;

    /**
     * Copies what makes this the item it is onto another form of it: the plain item and the holding one
     * ({@link ItemContainerData}) are different classes, and ticking "Can hold things" swaps one for the other.
     */
    public void copyAttributesTo(ItemData aTarget) {
        aTarget.setId(getId());
        aTarget.setDescriptionData(getDescriptionData());
        aTarget.setCommandProviderData(getCommandProviderData());
        aTarget.setOrdersData(ordersData);
        aTarget.setCreatedAt(getCreatedAt());
        aTarget.setAdventureId(adventureId);
        aTarget.setLocationId(locationId);
        aTarget.setParentContainerId(parentContainerId);
        aTarget.setContainable(isContainable);
        aTarget.setWearable(isWearable);
        aTarget.setWorn(isWorn);
        aTarget.setLumen(lumen);
        aTarget.setWeight(weight);
    }

    @Override
    public String toString() {
        return "ItemData{" +
               "id=" + getId() +
               "isContainable=" + isContainable +
               ", isWearable=" + isWearable +
               ", isWorn=" + isWorn +
               ", parentContainer=" + parentContainerId +
               '}';
    }
}
