package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.parser.GenericCommand;

/** Maps a command: its description, its actions in order and its conditions, the latter two through the registries. */
@Service
public class CommandMapper implements Mapper<CommandData, Command> {

    private final CommandDescriptionMapper commandDescriptionMapper;
    private final ActionMappingRegistry actionMappings;
    private final ConditionMappingRegistry conditionMappings;

    public CommandMapper(CommandDescriptionMapper aCommandDescriptionMapper, ActionMappingRegistry anActionMappings,
                         ConditionMappingRegistry aConditionMappings) {
        commandDescriptionMapper = aCommandDescriptionMapper;
        actionMappings = anActionMappings;
        conditionMappings = aConditionMappings;
    }

    @Override
    public Command mapToBO(CommandData aCommandData, RunContext aRun) {
        Command result = new GenericCommand(commandDescriptionMapper.mapToBO(aCommandData.getCommandDescription(),
                                                                             aRun));
        result.setId(aCommandData.getId());
        for (ActionData actionData : aCommandData.getActions()) {
            result.addAction(actionMappings.toAction(actionData, aRun));
        }
        for (PreConditionData condition : aCommandData.getPreConditions()) {
            result.addPreCondition(conditionMappings.toCondition(condition, aRun));
        }
        return result;
    }
}
