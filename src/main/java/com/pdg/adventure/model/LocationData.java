package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.HashSet;
import java.util.Set;


/** A location. It is stored inside its adventure, together with its container and the items in it. */
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LocationData extends ThingData {
    public static final int DEFAULT_MAX_ITEMS = 99;

    private ItemContainerData itemContainerData;
    private Set<DirectionData> directionsData = new HashSet<>();

    // How many things can lie here. It counts instead of the maxSize of the container data, which every location was
    // stored with (10) before authors could set a limit. The initializer also applies to those locations: Spring Data
    // leaves a missing field untouched.
    private int maxItems = DEFAULT_MAX_ITEMS;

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
