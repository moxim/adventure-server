package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.annotation.AutoMapperRegistrationProcessor;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.Workflow;
import com.pdg.adventure.server.mapper.action.MessageActionMapper;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.support.FakeSessionScopeConfig;

/**
 * Exercises the full, real mapper-dispatch chain that WorkflowMapperTest and LoadAdventureActionTest
 * each mock away: authored WorkflowData -> real CommandMapper.mapToBO -> real
 * MapperSupporter.getMapper(MessageActionData.class) -> the auto-registered MessageActionMapper ->
 * a runtime Command executed by gameContext.runWorkflowTwo(), the exact call
 * GameLoop.processCommand() makes after each parsed sub-command.
 */
class WorkflowMapperRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void authoredWorkflowCommand_executesThroughRealMapperRegistry_whenGameLoopPreProcessesCommands() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         MapperSupporter.class,
                         AutoMapperRegistrationProcessor.class, CommandDescriptionMapper.class,
                         CommandMapper.class, MessageActionMapper.class, WorkflowMapper.class);
        context.refresh();

        GameContext gameContext = context.getBean(GameContext.class);
        WorkflowMapper workflowMapper = context.getBean(WorkflowMapper.class);

        CommandData commandData = new CommandData(new CommandDescriptionData("shiver||"));
        MessageActionData messageAction = new MessageActionData();
        messageAction.setMessageId("THE_ROOM_GROWS_COLD");
        commandData.addAction(messageAction);

        WorkflowData workflowData = new WorkflowData();
        workflowData.getCommands().add(commandData);
        gameContext.setWorkflowData(workflowData);

        Workflow workflow = gameContext.setUpWorkflows();
        workflowMapper.populate(gameContext.getWorkflowData(), workflow);

        String resultMessage = gameContext.runWorkflowTwo().getResultMessage();

        assertThat(resultMessage).contains("THE_ROOM_GROWS_COLD");
    }

    @Test
    void authoredWorkflowCommandWithoutAVerb_tellsItsMessage_whenWorkflowTwoRuns() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         MapperSupporter.class,
                         AutoMapperRegistrationProcessor.class, CommandDescriptionMapper.class,
                         CommandMapper.class, MessageActionMapper.class, WorkflowMapper.class);
        context.refresh();

        GameContext gameContext = context.getBean(GameContext.class);
        WorkflowMapper workflowMapper = context.getBean(WorkflowMapper.class);

        CommandData commandData = new CommandData(new CommandDescriptionData("||"));
        MessageActionData messageAction = new MessageActionData();
        messageAction.setMessageId("A_BELL_TOLLS");
        commandData.addAction(messageAction);

        WorkflowData workflowData = new WorkflowData();
        workflowData.getCommands().add(commandData);
        gameContext.setWorkflowData(workflowData);

        Workflow workflow = gameContext.setUpWorkflows();
        workflowMapper.populate(gameContext.getWorkflowData(), workflow);

        String resultMessage = gameContext.runWorkflowTwo().getResultMessage();

        assertThat(resultMessage).contains("A_BELL_TOLLS");
    }

    @Test
    void authoredSubWorkflow_runsItsEntryWithoutAVerb_forWorkflowTwo_butNotWhenWordsAreMatched() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         MapperSupporter.class,
                         AutoMapperRegistrationProcessor.class, CommandDescriptionMapper.class,
                         CommandMapper.class, MessageActionMapper.class, WorkflowMapper.class);
        context.refresh();

        GameContext gameContext = context.getBean(GameContext.class);
        WorkflowMapper workflowMapper = context.getBean(WorkflowMapper.class);

        CommandData commandData = new CommandData(new CommandDescriptionData("||"));
        MessageActionData messageAction = new MessageActionData();
        messageAction.setMessageId("THE_WIZARD_LEAVES");
        commandData.addAction(messageAction);

        SubWorkflowData subWorkflow = new SubWorkflowData();
        subWorkflow.setId("t");
        subWorkflow.getCommands().add(commandData);
        WorkflowData workflowData = new WorkflowData();
        workflowData.getSubWorkflows().add(subWorkflow);
        gameContext.setWorkflowData(workflowData);

        Workflow workflow = gameContext.setUpWorkflows();
        workflowMapper.populate(gameContext.getWorkflowData(), workflow);
        // stands in for a CALL in a Workflow II entry
        Action calling = mock(Action.class);
        when(calling.execute()).thenAnswer(_ -> gameContext.callSubWorkflow("t"));
        GenericCommandDescription words = new GenericCommandDescription("tick");
        workflow.addWorkflowTwoEntry(words, new GenericCommand(words, calling));

        assertThat(gameContext.runWorkflowTwo().getResultMessage()).contains("THE_WIZARD_LEAVES");
        assertThat(gameContext.callSubWorkflow("t").getResultMessage()).isEmpty();
    }
}
