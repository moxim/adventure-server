package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.VariableData;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.support.TestRuns;

class VariableMapperTest {

    private final VariableMapper mapper = new VariableMapper();

    @Test
    void mapToBO_putsTheStartValuesIntoTheRunsOwnVariables() {
        VariableData data = new VariableData();
        data.setVariables(Map.of("lives", 3));
        RunContext run = TestRuns.empty();

        VariableProvider variables = mapper.mapToBO(data, run);

        assertThat(variables).isSameAs(run.variables());
        assertThat(run.variables().get("lives").get().value()).isEqualTo(3);
    }

    @Test
    void mapToBO_startsAVariableWithoutAStoredValueAtZero() {
        Map<String, Integer> stored = new HashMap<>();
        stored.put("score", null);
        VariableData data = new VariableData(stored);
        RunContext run = TestRuns.empty();

        mapper.mapToBO(data, run);

        assertThat(run.variables().get("score").get().value()).isZero();
    }
}
