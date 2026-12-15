package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.AutoDropActionData;
import com.pdg.adventure.model.action.AutoRemoveActionData;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.AutoWearActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.AutoDropAction;
import com.pdg.adventure.server.action.AutoRemoveAction;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.AutoWearAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.support.FakeSessionScopeConfig;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;
import com.pdg.adventure.server.storage.service.SavedGameService;
import static org.mockito.Mockito.mock;

/** Proves AutoTake/AutoDrop/AutoWear/AutoRemove survive real CommandMapper dispatch, i.e. their mappers are auto-registered. */
class AutoTakeDropRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void autoTakeAndAutoDropData_dispatchThroughTheRealMapperRegistry() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> mock(SavedGameService.class));
        context.refresh();
        CommandMapper commandMapper = context.getBean(CommandMapper.class);

        CommandData take = new CommandData(new CommandDescriptionData("take||~"));
        take.addAction(new AutoTakeActionData());
        CommandData drop = new CommandData(new CommandDescriptionData("drop||~"));
        drop.addAction(new AutoDropActionData());

        CommandData wear = new CommandData(new CommandDescriptionData("wear||~"));
        wear.addAction(new AutoWearActionData());
        CommandData remove = new CommandData(new CommandDescriptionData("remove||~"));
        remove.addAction(new AutoRemoveActionData());

        Command mappedTake = commandMapper.mapToBO(take, run());
        Command mappedDrop = commandMapper.mapToBO(drop, run());

        assertThat(mappedTake.getActions()).singleElement().isInstanceOf(AutoTakeAction.class);
        assertThat(mappedDrop.getActions()).singleElement().isInstanceOf(AutoDropAction.class);
        assertThat(commandMapper.mapToBO(wear, run()).getActions()).singleElement().isInstanceOf(AutoWearAction.class);
        assertThat(commandMapper.mapToBO(remove, run()).getActions()).singleElement().isInstanceOf(AutoRemoveAction.class);
    }

    private RunContext run() {
        return context.getBean(AdventureConfig.class).currentRun(context.getBean(GameContext.class));
    }
}
