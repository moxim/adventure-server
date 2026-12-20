package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.CommandDescription;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.location.GenericDirection;
import com.pdg.adventure.server.parser.GenericCommandDescription;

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
        direction.setShownWords(authoredWords(aDirectionData.getCommandData().getCommandDescription()));
        return direction;
    }

    // As stored: a word that has become a synonym is still what the player reads
    private static CommandDescription authoredWords(CommandDescriptionData someWords) {
        return new GenericCommandDescription(textOf(someWords.getVerb()), textOf(someWords.getAdjective()),
                                             textOf(someWords.getNoun()));
    }

    private static String textOf(Word aWordOrNull) {
        return aWordOrNull == null ? VocabularyData.EMPTY_STRING : aWordOrNull.getText();
    }

}
