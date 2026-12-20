package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.*;

import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VariableData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.Adventure;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.vocabulary.Vocabulary;

@Service
public class AdventureMapper implements Mapper<AdventureData, Adventure> {

    private final Mapper<VocabularyData, Vocabulary> vocabularyMapper;
    private final LocationMapper locationMapper;
    private final ItemContainerMapper containerMapper;
    private final Mapper<VariableData, VariableProvider> variableMapper;

    public AdventureMapper(VocabularyMapper aVocabularyMapper,
                           LocationMapper aLocationMapper,
                           ItemContainerMapper aContainerMapper,
                           VariableMapper aVariableMapper) {
        variableMapper = aVariableMapper;
        vocabularyMapper = aVocabularyMapper;
        locationMapper = aLocationMapper;
        containerMapper = aContainerMapper;
    }

    public Adventure mapToBO(AdventureData anAdventureData, RunContext aRun) {
        final Vocabulary vocabulary = vocabularyMapper.mapToBO(anAdventureData.getVocabularyData(), aRun);
        Adventure adventure = new Adventure(vocabulary, HashMap.newHashMap(4), new HashMap<>());
        // TODO: Review needed — the authored start values land in a provider of their own, which nothing reads: the run
        //  keeps its own variables (RunContext.variables()). Kept as it was; see docs/superpowers/open-minors.md.
        adventure.setVariableProvider(variableMapper.mapToBO(anAdventureData.getVariableData(), aRun));
        adventure.setId((anAdventureData.getId()));
        adventure.setTitle(anAdventureData.getTitle());
        Set<LocationData> locationDataSet = new HashSet<>(anAdventureData.getLocationData().values());
        List<LocationData> locationDataList = List.copyOf(locationDataSet);
        // Commands (and their conditions/actions) resolve item references by id, and may point at
        // an item anywhere in the adventure. So: register every location, container and item first
        // — including the player's pocket and the items that are not placed — and only then map any commands.
        List<Location> locationList = locationMapper.createLocations(locationDataList, aRun);
        locationMapper.registerItems(locationDataList, aRun);
        GenericContainer pocket = containerMapper.registerContainer(anAdventureData.getPlayerPocket(), aRun);
        containerMapper.registerUnplacedItems(anAdventureData.getUnplacedItems(), aRun);
        locationMapper.mapCommands(locationDataList, aRun);
        containerMapper.mapItemCommands(anAdventureData.getPlayerPocket(), aRun);
        containerMapper.mapItemCommands(anAdventureData.getUnplacedItems(), aRun);
        adventure.setLocations(locationList);
        adventure.setCurrentLocationId(anAdventureData.getCurrentLocationId());
        adventure.setPocket(pocket);
        return adventure;
    }

}
