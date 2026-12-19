package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.location.GenericDirection;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.support.DescriptionProvider;

@Service
public class LocationMapper implements Mapper<LocationData, Location> {

    private final DescriptionMapper descriptionMapper;
    private final ItemContainerMapper itemContainerMapper;
    private final DirectionMapper directionMapper;
    private final CommandProviderMapper commandProviderMapper;

    public LocationMapper(DescriptionMapper aDescriptionMapper,
                          ItemContainerMapper aItemContainerMapper,
                          DirectionMapper aDirectionMapper,
                          CommandProviderMapper aCommandProviderMapper) {
        descriptionMapper = aDescriptionMapper;
        itemContainerMapper = aItemContainerMapper;
        directionMapper = aDirectionMapper;
        commandProviderMapper = aCommandProviderMapper;
    }

    @Override
    public Location mapToBO(LocationData aLocationData, RunContext aRun) {
        Location mappedLocation = aRun.world().location(aLocationData.getId());
        if (mappedLocation != null) {
            return mappedLocation;
        }
        DescriptionProvider descriptionProvider = descriptionMapper.mapToBO(aLocationData.getDescriptionData(), aRun);
        if (descriptionProvider == null) {
            throw new IllegalArgumentException("DescriptionProvider is null");
        }
        Location location = new Location(descriptionProvider);
        location.setId(aLocationData.getId());
        aRun.world().add(location);
        location.setLight(aLocationData.getLumen());
        location.setTimesVisited(aLocationData.getTimesVisited());
        location.setPictureId(aLocationData.getPictureId());
        return location;
    }

    @Override
    public List<Location> mapToBOs(List<LocationData> aDataObjectList, RunContext aRun) {
        List<Location> result = createLocations(aDataObjectList, aRun);
        registerItems(aDataObjectList, aRun);
        mapCommands(aDataObjectList, aRun);
        return result;
    }

    /**
     * Phase 1: create and register the bare locations.
     */
    public List<Location> createLocations(List<LocationData> aDataObjectList, RunContext aRun) {
        List<Location> result = new ArrayList<>(aDataObjectList.size());
        for (LocationData dataObject : aDataObjectList) {
            result.add(mapToBO(dataObject, aRun));
        }
        return result;
    }

    /**
     * Phase 2: create the locations' item containers and register their items, without mapping
     * any commands yet.
     */
    public void registerItems(List<LocationData> aDataObjectList, RunContext aRun) {
        for (LocationData locationData : aDataObjectList) {
            Location location = aRun.world().location(locationData.getId());
            mapLocationItems(locationData, location, aRun);
        }
    }

    /**
     * Phase 3: map directions, item commands and location commands. Commands (and their
     * conditions/actions) resolve item and location references by id, so this phase must only
     * run once every item of the adventure is registered — including the player pocket's.
     */
    public void mapCommands(List<LocationData> aDataObjectList, RunContext aRun) {
        for (LocationData locationData : aDataObjectList) {
            Location location = aRun.world().location(locationData.getId());
            mapLocationDirections(locationData, location, aRun);
            itemContainerMapper.mapItemCommands(locationData.getItemContainerData(), aRun);
            mapLocationCommands(locationData, location, aRun);
        }
    }

    private void mapLocationItems(final LocationData aLocationData, final Location aLocation, RunContext aRun) {
        final ItemContainerData itemContainerData = aLocationData.getItemContainerData();
        final Container itemContainer = itemContainerMapper.registerContainer(itemContainerData, aRun);
        itemContainer.setMaxSize(aLocationData.getMaxItems());
        aLocation.setItemContainer(itemContainer);
    }

    private void mapLocationCommands(final LocationData locationData, final Location location, RunContext aRun) {
        final CommandProviderData commandProviderData = locationData.getCommandProviderData();
        final GenericCommandProvider commandProvider = commandProviderMapper.mapToBO(commandProviderData, aRun);
        location.setCommandProvider(commandProvider);
    }

    private void mapLocationDirections(final LocationData locationData, final Location location, RunContext aRun) {
        final Set<DirectionData> directionsData = locationData.getDirectionsData();
        for (DirectionData directionData : directionsData) {
            final GenericDirection direction = directionMapper.mapToBO(directionData, aRun);
            location.addDirection(direction);
        }
    }
}
