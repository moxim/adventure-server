package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.Workflow;
import com.pdg.adventure.support.TestMappings;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommandDescription;

@ExtendWith(MockitoExtension.class)
class WorkflowMapperTest {

    @Mock
    private CommandMapper commandMapper;

    @Mock
    private Command command;

    private WorkflowMapper workflowMapper;

    private final RunContext run = TestRuns.empty();

    @BeforeEach
    void setUp() {
        workflowMapper = new WorkflowMapper(commandMapper);
    }

    @Test
    void populate_addsMappedCommandsAsWorkflowTwo_soRunWorkflowTwoExecutesThem() {
        // Given: an authored CommandData in a WorkflowData
        CommandData commandData = new CommandData(new CommandDescriptionData("shiver||"));
        WorkflowData workflowData = new WorkflowData();
        workflowData.getCommands().add(commandData);

        GenericCommandDescription runtimeDescription = new GenericCommandDescription("shiver", "", "");
        when(commandMapper.mapToBO(commandData, run)).thenReturn(command);
        when(command.getDescription()).thenReturn(runtimeDescription);
        when(command.execute()).thenReturn(
                new CommandExecutionResult(ExecutionResult.State.SUCCESS, "The room grows cold."));

        GameContext gameContext = new GameContext();
        Workflow workflow = gameContext.setUpWorkflows();

        // When: populating the runtime workflow from the authored data
        workflowMapper.populate(workflowData, workflow, run);

        // Then: gameContext.runWorkflowTwo() - the call GameLoop.processCommand() makes before
        // each parsed sub-command - now executes the authored command.
        gameContext.runWorkflowTwo();

        verify(commandMapper).mapToBO(commandData, run);
        verify(command).execute();
    }

    @Test
    void populate_addsMappedCommandsAsWorkflowResponses_soRespondToExecutesThem() {
        // Given: an authored CommandData in a WorkflowData's response list
        CommandData commandData = new CommandData(new CommandDescriptionData("shiver||"));
        WorkflowData workflowData = new WorkflowData();
        workflowData.getInterceptorCommands().add(commandData);

        GenericCommandDescription runtimeDescription = new GenericCommandDescription("shiver", "", "");
        when(commandMapper.mapToBO(commandData, run)).thenReturn(command);
        when(command.getDescription()).thenReturn(runtimeDescription);
        when(command.execute()).thenReturn(
                new CommandExecutionResult(ExecutionResult.State.SUCCESS, "The room grows cold."));

        GameContext gameContext = new GameContext();
        Workflow workflow = gameContext.setUpWorkflows();

        // When: populating the runtime workflow from the authored data
        workflowMapper.populate(workflowData, workflow, run);

        // Then: gameContext.respondTo(...) - the fallback lookup GameLoop.runOneCommandSucceeded()
        // does when nothing local matched the verb - now finds and executes the authored command.
        ExecutionResult result = gameContext.respondTo(runtimeDescription);

        verify(commandMapper).mapToBO(commandData, run);
        verify(command).execute();
        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    // Workflow.respondTo() looks the runtime command up in a TreeMap keyed by
    // CommandDescription.compareTo(), i.e. by GenericCommandDescription.getDescription() string
    // equality - so an authored response only ever fires if CommandDescriptionMapper produces the
    // exact same verb/adjective/noun shape the Parser hands runOneCommandSucceeded() each turn. The
    // two tests above mock commandMapper entirely and so never exercise that mapping; this one uses
    // the real CommandDescriptionMapper + CommandMapper chain to prove a verb-only authored response
    // (adjective/noun left unset -> null Words) actually matches the Parser's verb + "" + "" shape
    // (see SimpleSentence's EMPTY_STRING defaults in Parser.java), not verb + null + null.
    @Test
    void populate_authoredVerbOnlyResponse_matchesParserStyleDescriptionAtRuntime() {
        CommandDescriptionMapper realDescriptionMapper = new CommandDescriptionMapper();
        CommandMapper realCommandMapper = new CommandMapper(realDescriptionMapper, TestMappings.actions(), TestMappings.conditions());
        WorkflowMapper realWorkflowMapper = new WorkflowMapper(realCommandMapper);

        CommandDescriptionData descriptionData =
                new CommandDescriptionData(new Word("shiver", Word.Type.VERB), null, null);
        CommandData commandData = new CommandData(descriptionData);
        WorkflowData workflowData = new WorkflowData();
        workflowData.getInterceptorCommands().add(commandData);

        GameContext gameContext = new GameContext();
        Workflow workflow = gameContext.setUpWorkflows();

        realWorkflowMapper.populate(workflowData, workflow, run);

        GenericCommandDescription parserStyleDescription = new GenericCommandDescription("shiver", "", "");
        ExecutionResult result = gameContext.respondTo(parserStyleDescription);

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    @Test
    void populate_addsMappedCommandsAsWorkflowOne_soRunWorkflowOneExecutesThem() {
        CommandData commandData = new CommandData(new CommandDescriptionData("arrive||"));
        WorkflowData workflowData = new WorkflowData();
        workflowData.getWorkflowOne().add(commandData);

        GenericCommandDescription runtimeDescription = new GenericCommandDescription("arrive", "", "");
        when(commandMapper.mapToBO(commandData, run)).thenReturn(command);
        when(command.getDescription()).thenReturn(runtimeDescription);
        when(command.execute()).thenReturn(
                new CommandExecutionResult(ExecutionResult.State.SUCCESS, "Welcome!"));

        GameContext gameContext = new GameContext();
        Workflow workflow = gameContext.setUpWorkflows();

        workflowMapper.populate(workflowData, workflow, run);

        gameContext.runWorkflowOne();

        verify(commandMapper).mapToBO(commandData, run);
        verify(command).execute();
    }
}
