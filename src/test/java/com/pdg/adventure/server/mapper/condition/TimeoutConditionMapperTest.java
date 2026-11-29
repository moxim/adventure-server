package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.support.MapperSupporter;

class TimeoutConditionMapperTest {

    private final TimeoutConditionMapper mapper =
            new TimeoutConditionMapper(mock(MapperSupporter.class), mock(GameContext.class));

    @Test
    void roundTrip_preservesTheId() {
        TimeoutConditionData original = new TimeoutConditionData();
        original.setId("round-trip-timeout");

        TimeoutConditionData roundTrip = mapper.mapToDO(mapper.mapToBO(original));

        assertThat(roundTrip.getId()).isEqualTo("round-trip-timeout");
    }
}
