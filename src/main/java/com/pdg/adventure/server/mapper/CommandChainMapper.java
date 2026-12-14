package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;


import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.parser.GenericCommandChain;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 55, description = "Command chain mapping")
public class CommandChainMapper implements Mapper<CommandChainData, CommandChain> {

    private final MapperSupporter mapperSupporter;
    private final Mapper<CommandData, Command> commandMapper;

    public CommandChainMapper(MapperSupporter aMapperSupporter,
                              CommandMapper aCommandMapper) {
        mapperSupporter = aMapperSupporter;
        commandMapper = aCommandMapper;
    }

    public CommandChain mapToBO(CommandChainData aData) {
        CommandChain result = new GenericCommandChain();
        result.setId(aData.getId());
        for (CommandData commandData : aData.getCommands()) {
            final Command command = commandMapper.mapToBO(commandData);
            result.addCommand(command);
        }
        return result;
    }
}
