package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.Objects;

import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.VariableData;
import com.pdg.adventure.server.support.VariableProvider;

/**
 * Puts the variables an author defined for an adventure, each at its start value, into the run's own
 * {@link VariableProvider} (a variable stored without a value starts at 0), so every game starts from the authored
 * state. {@code AdventureMapper} uses it whenever an adventure is loaded to run.
 */
@Service
public class VariableMapper implements Mapper<VariableData, VariableProvider> {

    /** @return the run's own variables, now holding the authored ones */
    @Override
    public VariableProvider mapToBO(VariableData from, RunContext aRun) {
        VariableProvider variables = aRun.variables();
        from.getVariables().forEach((name, value) -> variables.set(name, Objects.requireNonNullElse(value, 0)));
        return variables;
    }
}
