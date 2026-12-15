package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;


import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.server.parser.GenericCommandChain;

@Service
public class CommandChainMapper implements Mapper<CommandChainData, CommandChain> {

    private final Mapper<CommandData, Command> commandMapper;

    public CommandChainMapper(CommandMapper aCommandMapper) {
        commandMapper = aCommandMapper;
    }

    public CommandChain mapToBO(CommandChainData aData, RunContext aRun) {
        CommandChain result = new GenericCommandChain();
        result.setId(aData.getId());
        for (CommandData commandData : aData.getCommands()) {
            final Command command = commandMapper.mapToBO(commandData, aRun);
            result.addCommand(command);
        }
        return result;
    }
}
