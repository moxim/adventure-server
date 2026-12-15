package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.ExitAction;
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
import com.pdg.adventure.view.command.PreconditionActionFormatter;

/**
 * Proves an ExitActionData inside a CommandData survives real CommandMapper.mapToBO dispatch -
 * i.e. that the Exit mapping is actually registered with the ActionMappingRegistry, and that the authoring
 * grids name the action EXIT.
 */
class ExitActionRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void exitActionData_dispatchesThroughTheRealMapperRegistry_insideACommand() {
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
        commandData.addAction(new ExitActionData());

        Command command = commandMapper.mapToBO(commandData, run());

        assertThat(command.getActions()).hasSize(1);
        assertThat(command.getActions().getFirst()).isInstanceOf(ExitAction.class);
        assertThat(command.getActions().getFirst().isExit()).isTrue();
        assertThat(command.getActions().getFirst().isBreak()).isFalse();
    }

    @Test
    void exitActionData_isShownToTheAuthorAsExit() {
        PreconditionActionFormatter formatter = new PreconditionActionFormatter(new AdventureData());

        assertThat(formatter.formatAction(new ExitActionData())).isEqualTo("EXIT");
    }

    private RunContext run() {
        return context.getBean(AdventureConfig.class).currentRun(context.getBean(GameContext.class));
    }
}
