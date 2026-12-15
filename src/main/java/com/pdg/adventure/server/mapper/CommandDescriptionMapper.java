package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.parser.GenericCommandDescription;

@Service
public class CommandDescriptionMapper implements Mapper<CommandDescriptionData, CommandDescription> {

    @Override
    public CommandDescription mapToBO(CommandDescriptionData aCommandDescriptionData, RunContext aRun) {
        var verb = aCommandDescriptionData.getVerb() == null ? "" : aCommandDescriptionData.getVerb().getText();
        var adjective = aCommandDescriptionData.getAdjective() == null ? "" :
                        aCommandDescriptionData.getAdjective().getText();
        var noun = aCommandDescriptionData.getNoun() == null ? "" : aCommandDescriptionData.getNoun().getText();
        CommandDescription result = new GenericCommandDescription(verb, adjective, noun);
        result.setId(aCommandDescriptionData.getId());
        return result;
    }
}
