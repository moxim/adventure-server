package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.parser.GenericCommandDescription;

@Service
public class CommandDescriptionMapper implements Mapper<CommandDescriptionData, CommandDescription> {

    @Override
    public CommandDescription mapToBO(CommandDescriptionData aCommandDescriptionData, RunContext aRun) {
        // The parser hands over root words, so a command is known by them, too, even if the author used a synonym
        CommandDescription result = new GenericCommandDescription(Word.rootText(aCommandDescriptionData.getVerb()),
                                                                  Word.rootText(aCommandDescriptionData.getAdjective()),
                                                                  Word.rootText(aCommandDescriptionData.getNoun()));
        result.setId(aCommandDescriptionData.getId());
        return result;
    }
}
