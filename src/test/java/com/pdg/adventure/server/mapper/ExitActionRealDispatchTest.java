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
import com.pdg.adventure.server.annotation.AutoMapperRegistrationProcessor;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.mapper.action.ExitActionMapper;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.support.FakeSessionScopeConfig;
import com.pdg.adventure.view.command.PreconditionActionFormatter;

/**
 * Proves an ExitActionData inside a CommandData survives real CommandMapper.mapToBO dispatch -
 * i.e. that ExitActionMapper is actually registered with MapperSupporter, and that the authoring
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
                         MapperSupporter.class,
                         AutoMapperRegistrationProcessor.class, CommandDescriptionMapper.class,
                         CommandMapper.class, ExitActionMapper.class);
        context.refresh();

        CommandMapper commandMapper = context.getBean(CommandMapper.class);

        CommandData commandData = new CommandData(new CommandDescriptionData("jump||sea"));
        commandData.addAction(new ExitActionData());

        Command command = commandMapper.mapToBO(commandData);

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
}
