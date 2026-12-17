package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.pdg.adventure.server.mapping.ActionMapping.map;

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
import com.pdg.adventure.server.action.DiagnoseVariablesAction;
import com.pdg.adventure.server.action.IncrementVariableAction;
import com.pdg.adventure.server.action.PrintAction;
import com.pdg.adventure.server.action.RandomAction;
import com.pdg.adventure.server.action.SetVariableAction;
import com.pdg.adventure.server.action.SubtractVariableAction;
import com.pdg.adventure.server.action.TurnsAction;

/** Mappings of the actions that work on variables. */
@Component
public class VariableActionMappings implements ActionMappingCatalogue {

    @Override
    public List<ActionMapping<?>> mappings() {
        return List.of(
                map(SetVariableActionData.class, (d, run) -> new SetVariableAction(d.getVariableName(), d.getValue(),
                                                                                   run.variables())),
                map(IncrementVariableActionData.class, (d, run) -> new IncrementVariableAction(
                        d.getVariableName(), d.getValue(), run.variables())),
                map(DecrementVariableActionData.class, (d, run) -> new DecrementVariableAction(
                        d.getVariableName(), d.getValue(), run.variables())),
                map(AddVariableActionData.class, (d, run) -> new AddVariableAction(
                        d.getFirstVariableName(), d.getSecondVariableName(), run.variables())),
                map(SubtractVariableActionData.class, (d, run) -> new SubtractVariableAction(
                        d.getFirstVariableName(), d.getSecondVariableName(), run.variables())),
                map(RandomActionData.class, (d, run) -> new RandomAction(d.getVariableName(), run.variables())),
                map(PrintActionData.class, (d, run) -> new PrintAction(d.getVariableName(), run.variables())),
                map(DiagnoseVariableActionData.class, (d, run) -> new DiagnoseVariableAction(d.getVariableName(),
                                                                                             run.variables())),
                map(DiagnoseVariablesActionData.class, (d, run) -> new DiagnoseVariablesAction(run.variables())),
                map(TurnsActionData.class, (d, run) -> new TurnsAction(run.variables())));
    }
}
