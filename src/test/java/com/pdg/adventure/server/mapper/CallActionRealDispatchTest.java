package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.action.CallAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.Workflow;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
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
 * Proves a CallActionData inside a CommandData survives real CommandMapper.mapToBO dispatch -
 * i.e. that the Call mapping is actually registered with the ActionMappingRegistry, and that the action it
 * builds runs the sub-workflow of the game context.
 */
class CallActionRealDispatchTest {

    private AnnotationConfigApplicationContext context;
    private Workflow workflow;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(FakeSessionScopeConfig.class, GameContext.class, AdventureConfig.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> mock(SavedGameService.class));
        context.refresh();
        workflow = context.getBean(GameContext.class).setUpWorkflows();
        GenericCommandDescription words = new GenericCommandDescription("turn", "dial");
        workflow.addSubWorkflowEntry("t", words, new GenericCommand(words, new MessageAction("The dial turns.")));
    }

    @AfterEach
    void closeContext() {
        context.close();
    }

    @Test
    void callActionData_dispatchesThroughTheRealMapperRegistry_andRunsTheTable() {
        Action action = mapped("t");
        assertThat(action).isInstanceOf(CallAction.class);
        assertThat(action.isInformationalOnly()).isFalse();

        assertThat(runFromWorkflowTwo(action).getResultMessage()).isEqualTo("The dial turns.");
    }

    @Test
    void callWithoutATable_doesNothing() {
        ExecutionResult result = runFromWorkflowTwo(mapped(null));

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEmpty();
    }

    @Test
    void mapToBO_keepsTheTableId() {
        CallAction action = (CallAction) mapped("t");

        assertThat(action.getSubWorkflowId()).isEqualTo("t");
    }

    private Action mapped(String aSubWorkflowId) {
        CallActionData data = new CallActionData();
        data.setSubWorkflowId(aSubWorkflowId);
        CommandData commandData = new CommandData(new CommandDescriptionData("jump||sea"));
        commandData.addAction(data);

        Command command = context.getBean(CommandMapper.class).mapToBO(commandData, run());

        assertThat(command.getActions()).hasSize(1);
        return command.getActions().getFirst();
    }

    private ExecutionResult runFromWorkflowTwo(Action anAction) {
        GenericCommandDescription words = new GenericCommandDescription("jump", "sea");
        workflow.addWorkflowTwoEntry(words, new GenericCommand(words, anAction));
        return workflow.runWorkflowTwo();
    }

    private RunContext run() {
        return context.getBean(AdventureConfig.class).currentRun(context.getBean(GameContext.class));
    }
}
