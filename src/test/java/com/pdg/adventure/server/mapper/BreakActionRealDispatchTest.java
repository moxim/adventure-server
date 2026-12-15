package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.BreakAction;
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

/**
 * Proves a BreakActionData inside a CommandData survives real CommandMapper.mapToBO dispatch -
 * i.e. that the Break mapping is registered with
 * the ActionMappingRegistry, rather than only working under the mocked registry that
 * BreakActionMapperTest exercises. A missing registration here would surface as an NPE
 * (no mapping is found) the moment an author saves a command with a Break
 * action and the adventure is reloaded - not caught by any unit test that mocks the registry.
 */
class BreakActionRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void breakActionData_dispatchesThroughTheRealMapperRegistry_insideACommand() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> mock(SavedGameService.class));
        context.refresh();

        CommandMapper commandMapper = context.getBean(CommandMapper.class);

        CommandData commandData = new CommandData(new CommandDescriptionData("jump||sea"));
        commandData.addAction(new BreakActionData());

        Command command = commandMapper.mapToBO(commandData, run());

        assertThat(command.getActions()).hasSize(1);
        assertThat(command.getActions().getFirst()).isInstanceOf(BreakAction.class);
        assertThat(command.getActions().getFirst().isBreak()).isTrue();
    }

    private RunContext run() {
        return context.getBean(AdventureConfig.class).currentRun(context.getBean(GameContext.class));
    }
}
