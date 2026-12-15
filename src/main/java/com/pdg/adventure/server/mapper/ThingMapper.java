package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.Thing;

@Service
public class ThingMapper implements Mapper<ThingData, Thing> {

    private final Mapper<DescriptionData, DescriptionProvider> descriptionMapper;
    private final Mapper<CommandProviderData, GenericCommandProvider> commandProviderMapper;

    public ThingMapper(DescriptionMapper aDescriptionMapper,
                       CommandProviderMapper aCommandProviderMapper) {
        descriptionMapper = aDescriptionMapper;
        commandProviderMapper = aCommandProviderMapper;
    }

    public Thing mapToBO(ThingData aThingData, RunContext aRun) {
        Thing result = new Thing(descriptionMapper.mapToBO(aThingData.getDescriptionData(), aRun));
        result.setId(aThingData.getId());
        result.setCommandProvider(commandProviderMapper.mapToBO(aThingData.getCommandProviderData(), aRun));
        return result;
    }
}
