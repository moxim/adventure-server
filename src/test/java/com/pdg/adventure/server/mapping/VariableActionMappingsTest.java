package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariablesActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.action.TurnsActionData;
import com.pdg.adventure.server.action.AddVariableAction;
import com.pdg.adventure.server.action.DecrementVariableAction;
import com.pdg.adventure.server.action.DiagnoseVariableAction;
import com.pdg.adventure.server.action.IncrementVariableAction;
import com.pdg.adventure.server.action.PrintAction;
import com.pdg.adventure.server.action.RandomAction;
import com.pdg.adventure.server.action.SetVariableAction;
import com.pdg.adventure.server.action.SubtractVariableAction;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.support.TestRuns;

/** The mappings of {@link VariableActionMappings}; carries over the assertions of the former per-type mapper tests. */
class VariableActionMappingsTest {

    private final ActionMappingRegistry registry = new ActionMappingRegistry(List.of(new VariableActionMappings()));
    private final RunContext run = TestRuns.empty();

    private Action map(ActionData aData) {
        aData.setId("id");
        return registry.toAction(aData, run);
    }

    @Test
    void setVariable_writesTheRunsVariables() {
        SetVariableActionData data = new SetVariableActionData("score", 7);

        ((SetVariableAction) map(data)).execute();

        assertThat(run.variables().getAllAsMap()).containsEntry("score", 7);
    }

    @Test
    void increment_buildsActionWithNameAndValue() {
        IncrementVariableActionData data = new IncrementVariableActionData();
        data.setVariableName("score");
        data.setValue(2);

        IncrementVariableAction result = (IncrementVariableAction) map(data);

        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo(2);
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void decrement_buildsActionWithNameAndValue() {
        DecrementVariableActionData data = new DecrementVariableActionData();
        data.setVariableName("score");
        data.setValue(2);

        DecrementVariableAction result = (DecrementVariableAction) map(data);

        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo(2);
    }

    @Test
    void add_buildsActionWithBothNames() {
        AddVariableActionData data = new AddVariableActionData();
        data.setFirstVariableName("a");
        data.setSecondVariableName("b");

        AddVariableAction result = (AddVariableAction) map(data);

        assertThat(result.getFirstName()).isEqualTo("a");
        assertThat(result.getSecondName()).isEqualTo("b");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void subtract_buildsActionWithBothNames() {
        SubtractVariableActionData data = new SubtractVariableActionData();
        data.setFirstVariableName("a");
        data.setSecondVariableName("b");

        SubtractVariableAction result = (SubtractVariableAction) map(data);

        assertThat(result.getFirstName()).isEqualTo("a");
        assertThat(result.getSecondName()).isEqualTo("b");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void print_buildsActionWithName() {
        PrintActionData data = new PrintActionData();
        data.setVariableName("score");

        PrintAction result = (PrintAction) map(data);

        assertThat(result.getName()).isEqualTo("score");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void random_buildsActionWithName() {
        RandomActionData data = new RandomActionData();
        data.setVariableName("score");

        RandomAction result = (RandomAction) map(data);

        assertThat(result.getName()).isEqualTo("score");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void diagnoseVariable_printsTheRunsVariable() {
        run.variables().set("VISITED", 14);
        DiagnoseVariableActionData data = new DiagnoseVariableActionData();
        data.setVariableName("VISITED");

        DiagnoseVariableAction result = (DiagnoseVariableAction) map(data);

        assertThat(result.getId()).isEqualTo("id");
        assertThat(result.getName()).isEqualTo("VISITED");
        assertThat(result.execute().getResultMessage()).isEqualTo("VISITED : 14");
    }

    @Test
    void diagnoseVariables_listsTheRunsVariables() {
        run.variables().set("VISITED", 14);
        run.variables().set("TURNS", 3);

        assertThat(map(new DiagnoseVariablesActionData()).execute().getResultMessage())
                .isEqualTo("TURNS : 3\nVISITED : 14");
    }

    @Test
    void turns_readsTurnsFromTheRunsVariables() {
        run.variables().set("TURNS", 3);

        assertThat(map(new TurnsActionData()).execute().getResultMessage()).isEqualTo("You have taken 3 turns.");
    }
}
