package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.CommandChain;
import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.GenericCommandProvider;

@Service
public class CommandProviderMapper implements Mapper<CommandProviderData, GenericCommandProvider> {

    private final Mapper<CommandChainData, CommandChain> commandChainMapper;

    public CommandProviderMapper(CommandChainMapper aCommandChainMapper) {
        commandChainMapper = aCommandChainMapper;
    }

    // mapToBO reads only chain VALUES, never the DO map's key - so a legacy document (keyed by
    // the old "verb|adjective|noun" spec string, from before commands were re-keyed by stable
    // chain id) loads correctly with no special-case handling.
    @Override
    public GenericCommandProvider mapToBO(CommandProviderData aData, RunContext aRun) {
        GenericCommandProvider result = new GenericCommandProvider();
        result.setId(aData.getId());
        for (CommandChainData chainData : aData.getAvailableCommands().values()) {
            final CommandChain commandChain = commandChainMapper.mapToBO(chainData, aRun);
            final CommandDescription description = commandChain.getCommands().isEmpty()
                    ? new GenericCommandDescription(VocabularyData.EMPTY_STRING)
                    : commandChain.getCommands().getFirst().getDescription();
            // Chains stored under different words mean the same once one word is a synonym of the other: keep both
            final CommandChain present = result.getAvailableCommands().putIfAbsent(description, commandChain);
            if (present != null) {
                commandChain.getCommands().forEach(present::addCommand);
            }
        }
        return result;
    }

}
