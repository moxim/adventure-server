package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.server.location.GenericDirection;

@Service
public class DirectionMapper implements Mapper<DirectionData, GenericDirection> {

    private final Mapper<CommandData, Command> commandMapper;

    public DirectionMapper(CommandMapper aCommandMapper) {
        commandMapper = aCommandMapper;
    }

    @Override
    public GenericDirection mapToBO(DirectionData aDirectionData, RunContext aRun) {
        Command command = commandMapper.mapToBO(aDirectionData.getCommandData(), aRun);
        boolean mustMentionDestination = aDirectionData.isDestinationMustBeMentioned();
        String locationId = aDirectionData.getDestinationId();
        GenericDirection direction = new GenericDirection(aRun.world().locations(), command, locationId,
                                                          mustMentionDestination);
        direction.setId(aDirectionData.getId());
        return direction;
    }

}
