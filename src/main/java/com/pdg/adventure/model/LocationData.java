package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.HashSet;
import java.util.Set;


/** A location. It is stored inside its adventure, together with its container and the items in it. */
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LocationData extends ThingData {
    private ItemContainerData itemContainerData;
    private Set<DirectionData> directionsData = new HashSet<>();

    private int timesVisited;
    private int lumen = 50;
    private String pictureId;
    /** The world map grid cell (0 to 19, column left to right, row top to bottom); both null while unplaced. */
    private Integer mapColumn;
    private Integer mapRow;

    public LocationData() {
        timesVisited = 0;
        itemContainerData = new ItemContainerData(getId());
    }

    @Override
    public String toString() {
        return "LocationData{" +
               "id=" + getId() +
               "itemContainerDataId=" + (itemContainerData != null ? itemContainerData.getId() : "null") +
               "}";
    }
}
