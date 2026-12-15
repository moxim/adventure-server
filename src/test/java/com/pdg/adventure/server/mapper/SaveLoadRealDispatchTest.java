package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.LoadGameActionData;
import com.pdg.adventure.model.action.SaveGameActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.LoadGameAction;
import com.pdg.adventure.server.action.SaveGameAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.support.FakeSessionScopeConfig;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;

/** Proves SaveGame/LoadGame survive real CommandMapper dispatch, i.e. their mappers are auto-registered. */
class SaveLoadRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void saveAndLoadGameData_dispatchThroughTheRealMapperRegistry() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> new SavedGameService(mock(SavedGameRepository.class)));
        context.refresh();
        CommandMapper commandMapper = context.getBean(CommandMapper.class);

        CommandData save = new CommandData(new CommandDescriptionData("save||~"));
        save.addAction(new SaveGameActionData());
        CommandData load = new CommandData(new CommandDescriptionData("load||~"));
        load.addAction(new LoadGameActionData());

        Command mappedSave = commandMapper.mapToBO(save, run());
        Command mappedLoad = commandMapper.mapToBO(load, run());

        assertThat(mappedSave.getActions()).singleElement().isInstanceOf(SaveGameAction.class);
        assertThat(mappedLoad.getActions()).singleElement().isInstanceOf(LoadGameAction.class);
    }

    private RunContext run() {
        return context.getBean(AdventureConfig.class).currentRun(context.getBean(GameContext.class));
    }
}
